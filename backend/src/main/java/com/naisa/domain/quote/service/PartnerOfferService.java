package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.quote.domain.OfferChangeType;
import com.naisa.domain.quote.domain.OfferSubmitted;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteOfferStatus;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository.OfferRow;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 업체 견적의 제출과 변경. 항상 업체 행 → 요청 행 순서로 잠근다.
 * 업체 행 잠금은 같은 업체의 동시 제출과 관리자의 이용 정지를, 요청 행 잠금은 요청자의 취소를 한 줄로 세운다.
 * 잠금을 기다린 뒤 커밋된 최신 값을 읽도록 READ COMMITTED로 연다(MySQL 기본은 처음 읽은 스냅샷을 본다).
 */
@Service
@RequiredArgsConstructor
public class PartnerOfferService {

	private final PartnerAccessService accessService;
	private final PartnerQuoteAccess access;
	private final PartnerQuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;
	private final MatchLifecycle lifecycle;
	private final ObjectMapper objectMapper;
	private final ApplicationEventPublisher events;

	/**
	 * 신규 제출. 모집 중이고 마감 전이며 지금 대상인 업체만, 요청마다 한 번 낼 수 있다.
	 * 같은 submitKey로 다시 보내면(응답을 못 받은 재시도) 처음 낸 견적을 돌려주고, 다른 키면 409다.
	 * 동시 제출은 업체 행 잠금으로 한 줄로 세우고, DB의 UK(request_id, company_id)가 한 번 더 막는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PartnerOfferView submit(Long userId, Long requestId, String submitKey, OfferContent input, long totalWon) {
		String key = QuoteRequestService.normalizeKey(submitKey, "submitKey");
		OfferContent content = input.normalized();
		content.price().requireTotal(totalWon);
		Long companyId = accessService.lockOperable(userId).id();
		QuoteRequest request = lockRequest(requestId);
		var existing = offerRepository.findByRequest(requestId, companyId);
		if (existing.isPresent()) {
			if (!existing.get().submitKey().equals(key)) throw new BusinessException(ErrorCode.OFFER_DUPLICATE);
			return view(existing.get(), request, QuoteRequestService.now());
		}
		// 대상이 아닌 업체에는 마감 여부도 알리지 않는다.
		access.requireEligible(companyId, request);
		LocalDateTime now = QuoteRequestService.now();
		requireOpen(request, now);
		OfferRow row = row(content, request, userId, now);
		row.requestId = requestId;
		row.companyId = companyId;
		row.submitKey = key;
		try {
			offerRepository.insert(row);
		}
		catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.OFFER_DUPLICATE);
		}
		saveLines(row.id, content);
		record(row.id, OfferChangeType.SUBMITTED, content, userId, now);
		events.publishEvent(new OfferSubmitted(row.id, requestId, request.getProjectId(), companyId, row.totalWon));
		return view(offerRepository.findByRequest(requestId, companyId).orElseThrow(), request, now);
	}

	/**
	 * 수정. 모집 중인 요청의 철회하지 않은 본인 견적만 바꾼다. 유효기간이 지난 견적도 모집 중이면 새 기간으로 고칠 수 있다.
	 * 내용이 지금과 같으면 이력을 남기지 않고 그대로 돌려준다(재시도 포함). 화면이 본 revision이 오래됐으면 409다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PartnerOfferView update(Long userId, Long offerId, int revision, OfferContent input, long totalWon) {
		OfferContent content = input.normalized();
		content.price().requireTotal(totalWon);
		Long companyId = accessService.lockOperable(userId).id();
		QuoteRequest request = lockRequest(access.requireOwned(companyId, offerId).requestId());
		QuoteOffer offer = access.lockOwned(companyId, offerId);
		LocalDateTime now = QuoteRequestService.now();
		if (offer.status() != QuoteOfferStatus.SUBMITTED) throw new BusinessException(ErrorCode.OFFER_STATE_CONFLICT);
		if (contentOf(offer).equals(content)) return view(offer, request, now);
		requireOpen(request, now);
		OfferRow row = row(content, request, userId, now);
		row.id = offerId;
		if (offerRepository.update(row, revision) != 1) throw new BusinessException(ErrorCode.OFFER_REVISION_CONFLICT);
		offerRepository.deleteCosts(offerId);
		offerRepository.deleteServices(offerId);
		saveLines(offerId, content);
		record(offerId, OfferChangeType.UPDATED, content, userId, now);
		return view(access.requireOwned(companyId, offerId), request, now);
	}

	/**
	 * 철회. 모집 중·마감된 요청의 본인 견적을 거둔다. 되돌리거나 같은 요청에 다시 낼 수 없다.
	 * 이미 철회했으면 그대로 돌려준다. 요청자가 취소한 요청의 견적은 바꾸지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PartnerOfferView withdraw(Long userId, Long offerId, String reason) {
		String text = QuoteInput.optionalText(reason, 255, "철회 사유");
		Long companyId = accessService.lockOperable(userId).id();
		QuoteRequest request = lockRequest(access.requireOwned(companyId, offerId).requestId());
		QuoteOffer offer = access.lockOwned(companyId, offerId);
		LocalDateTime now = QuoteRequestService.now();
		if (offer.status() == QuoteOfferStatus.WITHDRAWN) return view(offer, request, now);
		if (offer.status() != QuoteOfferStatus.SUBMITTED) throw new BusinessException(ErrorCode.OFFER_STATE_CONFLICT);
		if (request.getStatus() == QuoteRequestStatus.CANCELLED) {
			throw new BusinessException(ErrorCode.QUOTE_STATE_CONFLICT, "요청자가 취소한 요청입니다.");
		}
		offerRepository.withdraw(offerId, text, now);
		// 업체의 답을 기다리던 선택이면 함께 끝낸다. 확정된 견적은 위에서 막혔다.
		lifecycle.endByWithdrawal(request.getId(), offerId, userId, now);
		record(offerId, OfferChangeType.WITHDRAWN, contentOf(offer), userId, now);
		return view(access.requireOwned(companyId, offerId), request, now);
	}

	/** 본인 업체가 낸 견적(최근 변경 순). state를 비우면 전체 */
	@Transactional(readOnly = true)
	public OfferPage list(Long userId, QuoteOfferState state, int page, int size) {
		Long companyId = accessService.requireOperable(userId).id();
		LocalDateTime now = QuoteRequestService.now();
		long total = offerRepository.countOwned(companyId, state, now);
		List<QuoteOffer> offers = offerRepository.findAllOwned(companyId, state, now, size, (long) page * size);
		Map<Long, QuoteRequest> requests = offers.isEmpty() ? Map.of()
			: requestRepository.findByIds(offers.stream().map(QuoteOffer::requestId).toList()).stream()
				.collect(Collectors.toMap(QuoteRequest::getId, Function.identity()));
		return new OfferPage(offers.stream().map(offer -> OfferSummary.of(offer, requests.get(offer.requestId()), now))
			.toList(), page, size, total, (int) ((total + size - 1) / size));
	}

	@Transactional(readOnly = true)
	public PartnerOfferView get(Long userId, Long offerId) {
		QuoteOffer offer = access.requireOwned(accessService.requireOperable(userId).id(), offerId);
		return view(offer, requestRepository.findByIds(List.of(offer.requestId())).getFirst(), QuoteRequestService.now());
	}

	/** 본인 견적의 변경 이력(최근 순) */
	@Transactional(readOnly = true)
	public List<PartnerOfferRevision> revisions(Long userId, Long offerId) {
		access.requireOwned(accessService.requireOperable(userId).id(), offerId);
		return offerRepository.findRevisions(offerId).stream().map(row -> new PartnerOfferRevision(row.revision(),
			row.changeType(), row.totalWon(), objectMapper.readValue(row.content(), OfferContent.class),
			row.createdAt())).toList();
	}

	private void record(Long offerId, OfferChangeType type, OfferContent content, Long userId, LocalDateTime now) {
		offerRepository.insertRevision(offerId, type, objectMapper.writeValueAsString(content), userId, now);
	}

	public record OfferSummary(Long id, PartnerOfferView.RequestInfo request, QuoteOfferState state, int revision,
		long totalWon, LocalDateTime validUntil, LocalDateTime submittedAt, LocalDateTime updatedAt) {

		static OfferSummary of(QuoteOffer offer, QuoteRequest request, LocalDateTime now) {
			return new OfferSummary(offer.id(), PartnerOfferView.RequestInfo.of(request, now), offer.stateAt(now),
				offer.revision(), offer.totalWon(), offer.validUntil(), offer.submittedAt(), offer.updatedAt());
		}
	}

	public record OfferPage(List<OfferSummary> content, int page, int size, long totalElements, int totalPages) {
	}

	private QuoteRequest lockRequest(Long requestId) {
		requestRepository.findPublished(requestId).orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		return requestRepository.lock(requestId).orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
	}

	private static void requireOpen(QuoteRequest request, LocalDateTime now) {
		if (PartnerQuoteAccess.statusAt(request, now) != QuoteRequestStatus.OPEN) {
			throw new BusinessException(ErrorCode.OFFER_REQUEST_CLOSED);
		}
	}

	private static OfferRow row(OfferContent content, QuoteRequest request, Long userId, LocalDateTime now) {
		OfferRow row = new OfferRow();
		row.baseWon = content.price().baseWon();
		row.totalWon = content.price().totalWon();
		row.vehicleSize = content.transport().vehicleSize().name();
		row.vehicleCount = content.transport().vehicleCount();
		row.crewCount = content.transport().crewCount();
		row.validUntil = OfferValidity.untilUtc(content.validUntilDate(), LocalDate.now(QuoteSchedule.KST),
			request.getMoveDate());
		row.userId = userId;
		row.now = now;
		return row;
	}

	private void saveLines(Long offerId, OfferContent content) {
		var costs = content.costs();
		if (!costs.isEmpty()) offerRepository.insertCosts(offerId, costs);
		var services = content.terms().includedServices();
		if (!services.isEmpty()) offerRepository.insertServices(offerId, services);
	}

	private OfferContent contentOf(QuoteOffer offer) {
		return OfferContent.of(offer, offerRepository.findCosts(offer.id()), offerRepository.findServices(offer.id()));
	}

	private PartnerOfferView view(QuoteOffer offer, QuoteRequest request, LocalDateTime now) {
		return PartnerOfferView.of(offer, contentOf(offer), request, now);
	}
}
