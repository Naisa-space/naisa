package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.partner.service.PartnerInput;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.MovingMatchRepository.MatchRow;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteRequestRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 요청자의 업체 선택과 매칭. 조회는 프로젝트 참여자 모두, 선택·취소처럼 업체와 약속을 바꾸는 일은 OWNER만 한다.
 * 잠금 순서는 프로젝트 → 요청이다. 업체 쪽은 업체 → 요청 순서라 서로 엇갈리지 않는다.
 */
@Service
@RequiredArgsConstructor
public class RequesterMatchService {

	private final ProjectService projectService;
	private final QuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;
	private final MovingMatchRepository matchRepository;
	private final PartnerDirectoryService directoryService;
	private final MatchLifecycle lifecycle;
	private final MatchViews matchViews;

	/**
	 * 받은 견적 하나를 골라 업체의 답을 기다린다. 같은 selectKey로 다시 보내면 처음 만든 매칭을 돌려준다.
	 * 화면에서 본 버전과 지금 버전이 다르면 조건이 바뀐 것이므로 최신 견적을 다시 확인하게 409로 막는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView select(Long projectId, Long requestId, Long userId, MatchSelection selection) {
		requireOwner(projectId, userId);
		String key = QuoteRequestService.normalizeKey(selection.selectKey(), "selectKey");
		String contactName = QuoteInput.optionalText(selection.contactName(), 50, "연락받을 분 이름");
		if (contactName == null) throw new BusinessException(ErrorCode.INVALID_INPUT, "연락받을 분 이름을 입력해 주세요.");
		String contactPhone = PartnerInput.phone(selection.contactPhone());
		projectService.lockActiveProject(projectId);
		QuoteRequest request = requestRepository.lock(projectId, requestId)
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		var existing = matchRepository.findByKey(requestId, key);
		if (existing.isPresent()) return view(existing.get(), userId);
		lifecycle.expireOverdue();
		if (matchRepository.findOccupying(projectId).isPresent()) throw new BusinessException(ErrorCode.MATCH_ACTIVE_EXISTS);
		LocalDateTime now = QuoteRequestService.now();
		QuoteOffer offer = requireSelectable(request, selection, now);
		MatchRow row = new MatchRow();
		row.projectId = projectId;
		row.requestId = requestId;
		matchViews.pin(row, offer);
		row.selectKey = key;
		row.contactName = contactName;
		row.contactPhone = contactPhone;
		row.userId = userId;
		row.now = now;
		try {
			matchRepository.insert(row);
		}
		catch (DuplicateKeyException exception) {
			// 잠금을 거치지 않은 선택이 있었더라도 DB의 UK(occupied_project_id)가 하나만 남긴다.
			throw new BusinessException(ErrorCode.MATCH_ACTIVE_EXISTS);
		}
		matchRepository.insertEvent(row.id, "SELECT", MatchState.PENDING, MatchSide.REQUESTER, userId, null, now);
		return view(find(projectId, row.id), userId);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView get(Long projectId, Long matchId, Long userId) {
		projectService.getProject(projectId, userId);
		lifecycle.expireOverdue();
		return view(find(projectId, matchId), userId);
	}

	/** 내가 소유한 모든 프로젝트의 매칭. 상태를 비우면 이력 전체 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchPage<RequesterMatchSummary> listMine(Long userId, List<MatchState> states, MatchSort sort, int page,
		int size) {
		return list(null, userId, states, sort, page, size);
	}

	/** 한 프로젝트의 매칭. 참여자 모두 본다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchPage<RequesterMatchSummary> listOfProject(Long projectId, Long userId, List<MatchState> states,
		MatchSort sort, int page, int size) {
		projectService.getProject(projectId, userId);
		return list(projectId, null, states, sort, page, size);
	}

	private MatchPage<RequesterMatchSummary> list(Long projectId, Long ownerId, List<MatchState> states, MatchSort sort,
		int page, int size) {
		lifecycle.expireOverdue();
		return MatchPage.of(matchRepository.findAllOfRequester(projectId, ownerId, states, sort, size, (long) page * size),
			page, size, matchRepository.countOfRequester(projectId, ownerId, states));
	}

	/** 확정된 업체의 연락처(OWNER). 확정 전이거나 취소·거절된 매칭이면 403이다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public CompanyContact contact(Long projectId, Long matchId, Long userId) {
		requireOwner(projectId, userId);
		return matchViews.companyContact(find(projectId, matchId));
	}

	/**
	 * 선택 취소처럼 매칭을 바꾸는 동작(OWNER). 요청 행을 잠근 뒤 매칭을 다시 읽어, 업체의 수락과 겹치면 먼저 처리된 쪽만 남는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView act(Long projectId, Long matchId, Long userId, MatchAction action, String reason) {
		requireOwner(projectId, userId);
		String text = QuoteInput.optionalText(reason, 255, "사유");
		requestRepository.lock(projectId, find(projectId, matchId).getRequestId());
		lifecycle.apply(find(projectId, matchId), action, MatchSide.REQUESTER, userId, text);
		return view(find(projectId, matchId), userId);
	}

	/** 모집 중이거나 마감된 요청이 받은 유효한 견적만 고를 수 있다. 이용이 정지된 업체는 답할 수 없어 막는다. */
	private QuoteOffer requireSelectable(QuoteRequest request, MatchSelection selection, LocalDateTime now) {
		if (request.getStatus() != QuoteRequestStatus.OPEN && request.getStatus() != QuoteRequestStatus.CLOSED) {
			throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT, "모집 중이거나 마감된 요청에서만 업체를 선택할 수 있습니다.");
		}
		QuoteOffer offer = offerRepository.findAllReceived(request.getId()).stream()
			.filter(received -> received.id().equals(selection.offerId())).findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.OFFER_NOT_FOUND));
		if (offer.revision() != selection.offerRevision()) {
			throw new BusinessException(ErrorCode.OFFER_REVISION_CONFLICT,
				"확인하신 뒤 견적 내용이 바뀌었습니다. 최신 견적을 다시 확인해 주세요.");
		}
		if (offer.stateAt(now) != QuoteOfferState.VALID) {
			throw new BusinessException(ErrorCode.MATCH_OFFER_UNAVAILABLE, "유효기간이 지났거나 철회된 견적입니다.");
		}
		if (matchRepository.existsRejected(offer.id())) {
			throw new BusinessException(ErrorCode.MATCH_OFFER_UNAVAILABLE, "업체가 이미 거절한 견적입니다. 다른 견적을 선택해 주세요.");
		}
		if (!directoryService.isOperable(offer.companyId())) {
			throw new BusinessException(ErrorCode.MATCH_OFFER_UNAVAILABLE, "지금 서비스를 이용할 수 없는 업체입니다.");
		}
		return offer;
	}

	private MovingMatch find(Long projectId, Long matchId) {
		return matchRepository.findInProject(matchId, projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
	}

	private void requireOwner(Long projectId, Long userId) {
		if (!isOwner(projectId, userId)) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "프로젝트 소유자만 업체를 선택하고 매칭을 바꿀 수 있습니다.");
		}
	}

	private boolean isOwner(Long projectId, Long userId) {
		return projectService.getProject(projectId, userId).role() == ProjectRole.OWNER;
	}

	private MatchView view(MovingMatch match, Long userId) {
		return matchViews.view(match, isOwner(match.getProjectId(), userId) ? MatchSide.REQUESTER : null);
	}
}
