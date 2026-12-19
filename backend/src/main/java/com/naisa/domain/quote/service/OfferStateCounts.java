package com.naisa.domain.quote.service;

import java.util.List;

import com.naisa.domain.quote.domain.QuoteOfferState;

/** 받은 견적의 상태별 개수. 세 값의 합이 받은 견적 전체다. */
public record OfferStateCounts(int valid, int expired, int withdrawn) {

	static OfferStateCounts of(List<QuoteOfferState> states) {
		return new OfferStateCounts(count(states, QuoteOfferState.VALID), count(states, QuoteOfferState.EXPIRED),
			count(states, QuoteOfferState.WITHDRAWN));
	}

	private static int count(List<QuoteOfferState> states, QuoteOfferState target) {
		return (int) states.stream().filter(target::equals).count();
	}
}
