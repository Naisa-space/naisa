package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.MovingMatch;

/** 선택 당시의 견적. 비용 항목의 뜻과 총액 기준은 견적({@link ReceivedOfferView})과 같다. */
public record MatchOffer(int revision, long baseWon, List<OfferPrice.Line> details, List<OfferPrice.Line> fixedExtras,
	long totalWon, List<OfferTerms.Conditional> conditionalExtras, List<String> includedServices,
	OfferTransport transport, LocalDate validUntilDate, LocalDateTime validUntil) {

	static MatchOffer of(MovingMatch match, OfferContent content) {
		return new MatchOffer(match.getOfferRevision(), content.price().baseWon(), content.price().details(),
			content.price().fixedExtras(), match.getOfferTotalWon(), content.terms().conditionalExtras(),
			content.terms().includedServices(), content.transport(), content.validUntilDate(), match.getOfferValidUntil());
	}
}
