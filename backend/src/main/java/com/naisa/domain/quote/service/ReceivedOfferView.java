package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.QuoteOfferState;

/** 요청자가 보는 견적 상세. 비용 항목의 뜻과 총액 기준은 업체가 낸 견적({@link PartnerOfferView})과 같다.
 * {@code revision}은 업체를 선택할 때 확인한 조건을 가리키는 데 쓴다. */
public record ReceivedOfferView(
	Long id,
	OfferCompany company,
	QuoteOfferState state,
	int revision,
	boolean favorite,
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
	LocalDateTime withdrawnAt) {

	static ReceivedOfferView of(ReceivedOffer received, LocalDateTime now) {
		var offer = received.offer();
		var content = received.content();
		return new ReceivedOfferView(offer.id(), received.company(), offer.stateAt(now), offer.revision(),
			received.favorite(), offer.baseWon(),
			content.price().details(), content.price().fixedExtras(), offer.totalWon(),
			content.terms().conditionalExtras(), content.terms().includedServices(), content.transport(),
			content.validUntilDate(), offer.validUntil(), offer.submittedAt(), offer.updatedAt(),
			offer.withdrawnAt());
	}
}
