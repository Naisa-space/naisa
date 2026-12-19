package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteOfferStatus;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

/**
 * 업체가 보는 본인 견적. 요청 상태({@code request.status})와 견적 상태({@code state})는 서로 다른 값이다.
 * {@code editable}은 지금 수정할 수 있는지(철회하지 않았고 요청이 모집 중)다.
 * {@code withdrawable}은 지금 철회할 수 있는지(요청자가 취소하지 않은 요청)다.
 * {@code totalWon}은 조건부 추가 비용을 뺀 확정 총액이다.
 */
public record PartnerOfferView(
	Long id,
	RequestInfo request,
	QuoteOfferState state,
	int revision,
	boolean editable,
	boolean withdrawable,
	long baseWon,
	List<OfferPrice.Line> details,
	List<OfferPrice.Line> fixedExtras,
	long totalWon,
	List<OfferTerms.Conditional> conditionalExtras,
	List<String> includedServices,
	OfferTransport transport,
	LocalDate validUntilDate,
	LocalDateTime validUntil,
	LocalDateTime submittedAt,
	LocalDateTime updatedAt,
	LocalDateTime withdrawnAt,
	String withdrawReason) {

	/** 견적을 낸 요청. 지역은 시·도까지만 담는다. */
	public record RequestInfo(Long id, QuoteRequestStatus status, String fromRegion, String toRegion,
		LocalDate moveDate, String moveType, LocalDateTime closesAt) {

		static RequestInfo of(QuoteRequest request, LocalDateTime now) {
			return new RequestInfo(request.getId(), PartnerQuoteRequestService.statusAt(request, now),
				request.getFromRegion(), request.getToRegion(), request.getMoveDate(), request.getMoveType(),
				request.getClosesAt());
		}
	}

	static PartnerOfferView of(QuoteOffer offer, OfferContent content, QuoteRequest request, LocalDateTime now) {
		RequestInfo info = RequestInfo.of(request, now);
		return new PartnerOfferView(offer.id(), info, offer.stateAt(now), offer.revision(),
			offer.status() == QuoteOfferStatus.SUBMITTED && info.status() == QuoteRequestStatus.OPEN,
			offer.status() == QuoteOfferStatus.SUBMITTED && info.status() != QuoteRequestStatus.CANCELLED, offer.baseWon(),
			content.price().details(), content.price().fixedExtras(), offer.totalWon(),
			content.terms().conditionalExtras(), content.terms().includedServices(), content.transport(),
			content.validUntilDate(), offer.validUntil(), offer.submittedAt(), offer.updatedAt(),
			offer.withdrawnAt(), offer.withdrawReason());
	}
}
