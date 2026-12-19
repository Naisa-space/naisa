package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.quote.domain.MoveOutline;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestClosed;
import com.naisa.domain.quote.domain.QuoteRequestPublished;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.QuoteRequestRepository;
import com.naisa.domain.quote.repository.QuoteRequestRepository.NewRequest;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 프로젝트의 이사 견적 요청. 권한은 프로젝트 권한을 따른다.
 * 조회는 참여자 모두, 작성·임시 저장은 OWNER·EDITOR, 게시·취소·재요청은 OWNER만 한다.
 * 요청은 항상 경로의 프로젝트에서 찾으므로 다른 프로젝트 요청에는 닿지 않는다.
 */
@Service
@RequiredArgsConstructor
public class QuoteRequestService {

	private final ProjectService projectService;
	private final QuoteRequestRepository requestRepository;
	private final QuoteSnapshotService snapshotService;
	private final MatchLifecycle lifecycle;
	private final ApplicationEventPublisher events;

	/**
	 * 작성을 시작한다. 같은 createKey로 다시 보내면 처음 만든 요청을 돌려준다.
	 * 프로젝트 행을 잠가 진행 중 요청을 하나로 유지한다. 작성 중 요청이 있으면 그것을 이어서 쓰고,
	 * 게시된 요청이 있으면 409다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public QuoteRequestView create(Long projectId, Long userId, String createKey) {
		requireEditor(projectId, userId);
		String key = normalizeKey(createKey, "createKey");
		projectService.lockActiveProject(projectId);
		var existing = requestRepository.findByCreateKey(projectId, key);
		if (existing.isPresent()) {
			return view(existing.get());
		}
		for (QuoteRequest active : requestRepository.findActive(projectId)) {
			if (active.getStatus() == QuoteRequestStatus.DRAFT) return view(active);
			throw new BusinessException(ErrorCode.QUOTE_ACTIVE_EXISTS);
		}
		lifecycle.requireNoMatch(projectId);
		NewRequest row = new NewRequest(projectId, userId, key, null, now());
		requestRepository.insertDraft(row);
		return view(requestRepository.find(projectId, row.id).orElseThrow());
	}

	/** 이 프로젝트의 견적 요청 이력(최근 순). 참여자 모두 본다. */
	@Transactional
	public List<QuoteRequestSummary> list(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		closeExpired(projectId);
		return requestRepository.findAll(projectId).stream().map(QuoteRequestSummary::of).toList();
	}

	/** 이어서 작성: 이 프로젝트의 작성 중 요청. 없으면 null */
	@Transactional
	public QuoteRequestView findDraft(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return requestRepository.findActive(projectId).stream()
			.filter(request -> request.getStatus() == QuoteRequestStatus.DRAFT)
			.findFirst().map(this::view).orElse(null);
	}

	@Transactional
	public QuoteRequestView get(Long projectId, Long requestId, Long userId) {
		projectService.getProject(projectId, userId);
		closeExpired(projectId);
		return view(find(projectId, requestId));
	}

	/**
	 * 작성 중 요청을 저장한다(임시 저장). 보낸 항목만 바꾸고, 항목 안에서는 보낸 값으로 덮어쓴다(비운 칸은 지움).
	 * 게시·종료된 요청은 고칠 수 없다.
	 */
	@Transactional
	public QuoteRequestView saveDraft(Long projectId, Long requestId, Long userId, QuoteDraft draft) {
		requireEditor(projectId, userId);
		QuoteRequest request = requestRepository.lock(projectId, requestId)
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		if (request.getStatus() != QuoteRequestStatus.DRAFT) {
			throw new BusinessException(ErrorCode.QUOTE_NOT_EDITABLE);
		}
		LocalDateTime now = now();
		if (draft.origin() != null) requestRepository.updateOrigin(requestId, draft.origin().normalized(), now);
		if (draft.destination() != null) {
			requestRepository.updateDestination(requestId, draft.destination().normalized(), now);
		}
		if (draft.originCondition() != null) {
			requestRepository.updateOriginCondition(requestId, draft.originCondition().validated(), now);
		}
		if (draft.destinationCondition() != null) {
			requestRepository.updateDestinationCondition(requestId, draft.destinationCondition().validated(), now);
		}
		if (draft.schedule() != null) requestRepository.updateSchedule(requestId, draft.schedule().validated(), now);
		if (draft.services() != null) {
			QuoteServiceSelection services = draft.services().validated();
			requestRepository.updateMoveType(requestId, services.moveType(), now);
			requestRepository.deleteServices(requestId);
			if (!services.serviceOptions().isEmpty()) requestRepository.insertServices(requestId, services.serviceOptions());
		}
		if (draft.attachments() != null) {
			requestRepository.updateAttachments(requestId, draft.attachments().includeInventory(),
				draft.attachments().attachLayout(), now);
		}
		if (draft.memo() != null) {
			requestRepository.updateMemo(requestId, QuoteInput.optionalText(draft.memo(), 1000, "요청 사항"), now);
		}
		return view(find(projectId, requestId));
	}

	/**
	 * 게시. 필수 항목·첨부 상태를 확인하고, 이삿짐 고정본과 배치 버전을 만든 뒤 상태를 OPEN으로 바꾼다.
	 * 모두 한 트랜잭션이라 하나라도 실패하면 고정본·배치 버전·상태 변경이 함께 되돌려진다.
	 * 요청 행을 잠그므로 동시에·반복해서 눌러도 한 번만 게시되고, 이미 게시됐으면 그대로 돌려준다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public QuoteRequestView publish(Long projectId, Long requestId, Long userId) {
		requireOwner(projectId, userId);
		projectService.lockActiveProject(projectId);
		closeExpired(projectId);
		QuoteRequest request = requestRepository.lock(projectId, requestId)
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		if (request.getStatus() == QuoteRequestStatus.OPEN) return view(request);
		if (request.getStatus() != QuoteRequestStatus.DRAFT) throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT);
		lifecycle.requireNoMatch(projectId);
		List<String> missing = QuoteRequestView.missing(request, List.of());
		if (!missing.isEmpty()) {
			throw new BusinessException(ErrorCode.QUOTE_INCOMPLETE, "게시에 필요한 항목이 빠졌습니다: " + String.join(", ", missing));
		}
		LocalDateTime now = now();
		LocalDateTime closesAt = QuoteDeadline.closesAt(now, request.getMoveDate());
		if (closesAt.isBefore(now.plusHours(QuoteDeadline.MIN_OPEN_HOURS))) {
			throw new BusinessException(ErrorCode.QUOTE_SCHEDULE_INVALID,
				"이사일이 너무 가까워 견적을 모집할 시간이 없습니다. 이사 전날 18시까지 최소 12시간이 필요합니다.");
		}
		String snapshot = null;
		if (request.isIncludeInventory()) {
			snapshot = snapshotService.captureInventory(projectId, userId, now);
			if (snapshotService.readInventory(snapshot).items().isEmpty()) {
				throw new BusinessException(ErrorCode.QUOTE_INCOMPLETE, "이사 대상 이삿짐이 없습니다. 이삿짐을 추가하거나 첨부를 끄세요.");
			}
		}
		Long layoutVersionId = request.isAttachLayout() ? snapshotService.pinLayout(projectId, userId, requestId) : null;
		if (requestRepository.publish(requestId, snapshot, layoutVersionId, closesAt, now) != 1) {
			throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT);
		}
		events.publishEvent(new QuoteRequestPublished(requestId, request.getMoveType(), MoveOutline.of(request)));
		return view(find(projectId, requestId));
	}

	/**
	 * 취소(OWNER). 작성 중·모집 중·마감 요청을 취소한다. 이미 취소됐으면 그대로 돌려준다.
	 * 게시 당시 고정본은 지우지 않고 기록으로 남긴다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public QuoteRequestView cancel(Long projectId, Long requestId, Long userId, String reason) {
		requireOwner(projectId, userId);
		closeExpired(projectId);
		QuoteRequest request = requestRepository.lock(projectId, requestId)
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		if (request.getStatus() == QuoteRequestStatus.MATCHED) {
			throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT, "업체와 확정된 요청입니다. 매칭 취소를 요청해 주세요.");
		}
		if (request.getStatus() != QuoteRequestStatus.CANCELLED) {
			LocalDateTime now = now();
			requestRepository.cancel(requestId, QuoteInput.optionalText(reason, 255, "취소 사유"), now);
			lifecycle.endByRequestCancel(requestId, userId, now);
		}
		return view(find(projectId, requestId));
	}

	/**
	 * 재요청(OWNER). 마감·취소된 요청의 조건을 복사해 새 작성 중 요청을 만들고 이전 요청을 previousRequestId로 잇는다.
	 * 이전 요청과 그 고정본은 그대로 남는다. 진행 중 요청이 있으면 409, 같은 createKey 재시도는 처음 만든 요청을 돌려준다.
	 * 업체의 답을 기다리거나 확정·완료한 매칭이 있어도 409다.
	 * 지난 이사일은 복사하지 않는다. 이삿짐·배치도는 새로 게시할 때 그 시점으로 다시 고정한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public QuoteRequestView reRequest(Long projectId, Long requestId, Long userId, String createKey) {
		requireOwner(projectId, userId);
		String key = normalizeKey(createKey, "createKey");
		projectService.lockActiveProject(projectId);
		closeExpired(projectId);
		var existing = requestRepository.findByCreateKey(projectId, key);
		if (existing.isPresent()) return view(existing.get());
		QuoteRequest source = find(projectId, requestId);
		if (source.getStatus() != QuoteRequestStatus.CLOSED && source.getStatus() != QuoteRequestStatus.CANCELLED) {
			throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT, "마감되거나 취소된 요청만 다시 요청할 수 있습니다.");
		}
		lifecycle.requireNoMatch(projectId);
		if (!requestRepository.findActive(projectId).isEmpty()) throw new BusinessException(ErrorCode.QUOTE_ACTIVE_EXISTS);
		LocalDateTime now = now();
		NewRequest row = new NewRequest(projectId, userId, key, requestId, now);
		requestRepository.insertDraft(row);
		Long id = row.id;
		requestRepository.updateOrigin(id, new QuoteLocation(source.getFromPostalCode(), source.getFromAddress(),
			source.getFromAddressDetail(), source.getFromRegion()), now);
		requestRepository.updateDestination(id, new QuoteLocation(source.getToPostalCode(), source.getToAddress(),
			source.getToAddressDetail(), source.getToRegion()), now);
		QuoteRequestView copied = view(source);
		requestRepository.updateOriginCondition(id, copied.originCondition(), now);
		requestRepository.updateDestinationCondition(id, copied.destinationCondition(), now);
		boolean dateStillValid = source.getMoveDate() != null
			&& !source.getMoveDate().isBefore(java.time.LocalDate.now(QuoteSchedule.KST));
		requestRepository.updateSchedule(id, new QuoteSchedule(dateStillValid ? source.getMoveDate() : null,
			copied.schedule().preferredTime()), now);
		requestRepository.updateMoveType(id, source.getMoveType(), now);
		if (!copied.services().serviceOptions().isEmpty()) {
			requestRepository.insertServices(id, copied.services().serviceOptions());
		}
		requestRepository.updateAttachments(id, source.isIncludeInventory(), source.isAttachLayout(), now);
		requestRepository.updateMemo(id, source.getMemo(), now);
		return view(find(projectId, id));
	}

	/** 임시 저장 입력. null인 항목은 그대로 둔다. */
	public record QuoteDraft(QuoteLocation origin, QuoteLocation destination, QuoteSiteCondition originCondition,
		QuoteSiteCondition destinationCondition, QuoteSchedule schedule, QuoteServiceSelection services,
		String memo, Attachments attachments) {
	}

	/** 첨부 여부. 이삿짐 목록·배치도는 게시할 때 그 시점 값으로 고정한다. */
	public record Attachments(boolean includeInventory, boolean attachLayout) {
	}

	QuoteRequestView view(QuoteRequest request) {
		return QuoteRequestView.of(request, requestRepository.findServices(request.getId()));
	}

	/** 참여자만 본다. 다른 프로젝트 요청은 없는 것으로 본다. */
	QuoteRequest findVisible(Long projectId, Long requestId, Long userId) {
		projectService.getProject(projectId, userId);
		closeExpired(projectId);
		return find(projectId, requestId);
	}

	/**
	 * 마감 시각이 지난 모집(OPEN)을 CLOSED로 바꾼다. 조회할 때마다 이 프로젝트를 먼저 정리하고,
	 * 아무도 보지 않아도 1분마다 전체를 정리한다. 마감 뒤에는 고칠 수 없고 취소·재요청만 할 수 있다.
	 */
	void closeExpired(Long projectId) {
		LocalDateTime now = now();
		for (QuoteRequest request : requestRepository.findOverdue(projectId, now)) {
			if (requestRepository.close(request.getId(), now) == 1) {
				events.publishEvent(new QuoteRequestClosed(request.getId(), request.getProjectId(), MoveOutline.of(request)));
			}
		}
	}

	@Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
	@Transactional
	public void closeAllExpired() {
		closeExpired(null);
	}

	QuoteRequest find(Long projectId, Long requestId) {
		return requestRepository.find(projectId, requestId)
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
	}

	/** 작성·임시 저장 권한: OWNER·EDITOR */
	ProjectRole requireEditor(Long projectId, Long userId) {
		ProjectRole role = projectService.getProject(projectId, userId).role();
		if (role == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 견적 요청을 작성할 수 없습니다.");
		}
		return role;
	}

	/** 게시·취소·재요청 권한: OWNER */
	void requireOwner(Long projectId, Long userId) {
		if (projectService.getProject(projectId, userId).role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "프로젝트 소유자만 견적 요청을 게시·취소할 수 있습니다.");
		}
	}

	static String normalizeKey(String value, String field) {
		try {
			return UUID.fromString(value).toString();
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "는 UUID여야 합니다.");
		}
	}

	static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}
}
