package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.domain.QuoteOffer;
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
	private final PartnerDirectoryService directoryService;
	private final PartnerQuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;

	/** 신규 제출. 모집 중이고 마감 전이며 지금 대상인 업체만, 요청마다 한 번 낼 수 있다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PartnerOfferView submit(Long userId, Long requestId, String submitKey, OfferContent input, long totalWon) {
		String key = QuoteRequestService.normalizeKey(submitKey, "submitKey");
		OfferContent content = input.normalized();
		content.price().requireTotal(totalWon);
		Long companyId = accessService.lockOperable(userId).id();
		QuoteRequest request = lockRequest(requestId);
		if (offerRepository.findByRequest(requestId, companyId).isPresent()) {
			throw new BusinessException(ErrorCode.OFFER_DUPLICATE);
		}
		// 대상이 아닌 업체에는 마감 여부도 알리지 않는다.
		if (!directoryService.isEligible(companyId, request.getFromRegion(), request.getMoveType())) {
			throw new BusinessException(ErrorCode.QUOTE_NOT_FOUND);
		}
		LocalDateTime now = QuoteRequestService.now();
		requireOpen(request, now);
		OfferRow row = row(content, request, userId, now);
		row.requestId = requestId;
		row.companyId = companyId;
		row.submitKey = key;
		offerRepository.insert(row);
		saveLines(row.id, content);
		return view(offerRepository.findByRequest(requestId, companyId).orElseThrow(), request, now);
	}

	private QuoteRequest lockRequest(Long requestId) {
		requestRepository.findPublished(requestId).orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
		return requestRepository.lock(requestId).orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
	}

	private static void requireOpen(QuoteRequest request, LocalDateTime now) {
		if (PartnerQuoteRequestService.statusAt(request, now) != QuoteRequestStatus.OPEN) {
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
