package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferStatus;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 업체가 닿을 수 있는 요청과 견적. 업체 ID는 부르는 쪽이 로그인한 회원에서 구한 값이다.
 * 닿을 수 없는 대상은 모두 404로 답해 다른 업체·요청의 존재를 알리지 않는다.
 * <ul>
 * <li>요청·첨부: 모집 중이고 지금 대상인 업체, 또는 살아 있는 견적을 낸 업체(철회·매칭 마감·요청 취소로 닫힌다)
 * <li>제출: 지금 대상인 업체. 마감 여부는 그다음에 본다
 * <li>견적·이력: 그 견적을 낸 업체
 * </ul>
 */
@Component
@RequiredArgsConstructor
class PartnerQuoteAccess {

	private final PartnerDirectoryService directoryService;
	private final PartnerQuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;

	QuoteRequest requireReadable(Long companyId, Long requestId, LocalDateTime now) {
		QuoteRequest request = requestRepository.findPublished(requestId).orElseThrow(PartnerQuoteAccess::requestNotFound);
		QuoteRequestStatus status = statusAt(request, now);
		if (status == QuoteRequestStatus.OPEN && eligible(companyId, request)) return request;
		if (status != QuoteRequestStatus.CANCELLED && offerRepository.findByRequest(requestId, companyId)
			.filter(offer -> offer.status() == QuoteOfferStatus.SUBMITTED
				|| offer.status() == QuoteOfferStatus.MATCHED).isPresent()) {
			return request;
		}
		throw requestNotFound();
	}

	void requireEligible(Long companyId, QuoteRequest request) {
		if (!eligible(companyId, request)) throw requestNotFound();
	}

	QuoteOffer requireOwned(Long companyId, Long offerId) {
		return offerRepository.findOwned(offerId, companyId)
			.orElseThrow(() -> new BusinessException(ErrorCode.OFFER_NOT_FOUND));
	}

	/** 요청을 잠근 뒤에만 부른다(잠금 순서: 업체 → 요청 → 견적). */
	QuoteOffer lockOwned(Long companyId, Long offerId) {
		return offerRepository.lockOwned(offerId, companyId)
			.orElseThrow(() -> new BusinessException(ErrorCode.OFFER_NOT_FOUND));
	}

	/** 마감 정리 작업이 돌기 전이라도 마감 시각이 지났으면 CLOSED로 본다. */
	static QuoteRequestStatus statusAt(QuoteRequest request, LocalDateTime now) {
		return request.getStatus() == QuoteRequestStatus.OPEN && !request.getClosesAt().isAfter(now)
			? QuoteRequestStatus.CLOSED : request.getStatus();
	}

	private boolean eligible(Long companyId, QuoteRequest request) {
		return directoryService.isEligible(companyId, request.getFromRegion(), request.getMoveType());
	}

	private static BusinessException requestNotFound() {
		return new BusinessException(ErrorCode.QUOTE_NOT_FOUND);
	}
}
