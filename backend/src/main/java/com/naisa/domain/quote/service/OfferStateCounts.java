package com.naisa.domain.quote.service;

import java.util.List;

import com.naisa.domain.quote.domain.QuoteOfferState;

/** 받은 견적의 상태별 개수. 모두 더하면 받은 견적 전체다. */
public record OfferStateCounts(int matched, int valid, int expired, int closed, int withdrawn) {

	static OfferStateCounts of(List<QuoteOfferState> states) {
		return new OfferStateCounts(count(states, QuoteOfferState.MATCHED), count(states, QuoteOfferState.VALID),
			count(states, QuoteOfferState.EXPIRED), count(states, QuoteOfferState.CLOSED),
			count(states, QuoteOfferState.WITHDRAWN));
	}

	private static int count(List<QuoteOfferState> states, QuoteOfferState target) {
		return (int) states.stream().filter(target::equals).count();
	}
}
