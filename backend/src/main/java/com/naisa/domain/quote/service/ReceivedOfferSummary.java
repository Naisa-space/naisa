package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.QuoteOfferState;

/**
 * 요청자가 받은 견적 한 줄. {@code totalWon}은 조건부 추가 비용을 뺀 확정 총액이고,
 * 조건부 비용이 몇 개 있는지는 {@code conditionalExtraCount}로 알린다.
 */
public record ReceivedOfferSummary(
	Long id,
	OfferCompany company,
	QuoteOfferState state,
	boolean favorite,
	long totalWon,
	int conditionalExtraCount,
	List<String> includedServices,
	OfferTransport transport,
	LocalDate validUntilDate,
	LocalDateTime validUntil,
	LocalDateTime submittedAt,
	LocalDateTime updatedAt,
	LocalDateTime withdrawnAt) {

	static ReceivedOfferSummary of(ReceivedOffer received, LocalDateTime now) {
		var offer = received.offer();
		var content = received.content();
		return new ReceivedOfferSummary(offer.id(), received.company(), offer.stateAt(now), received.favorite(), offer.totalWon(),
			content.terms().conditionalExtras().size(), content.terms().includedServices(), content.transport(),
			content.validUntilDate(), offer.validUntil(), offer.submittedAt(), offer.updatedAt(),
			offer.withdrawnAt());
	}
}
