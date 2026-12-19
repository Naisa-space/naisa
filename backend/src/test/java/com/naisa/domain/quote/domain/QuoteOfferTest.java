package com.naisa.domain.quote.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class QuoteOfferTest {

	static final LocalDateTime UNTIL = LocalDateTime.of(2027, 1, 10, 14, 59, 59);

	@Test
	void stateFollowsValidityAndWithdrawalWins() {
		assertThat(offer(QuoteOfferStatus.SUBMITTED).stateAt(UNTIL)).isEqualTo(QuoteOfferState.VALID);
		assertThat(offer(QuoteOfferStatus.SUBMITTED).stateAt(UNTIL.plusSeconds(1))).isEqualTo(QuoteOfferState.EXPIRED);
		assertThat(offer(QuoteOfferStatus.WITHDRAWN).stateAt(UNTIL.minusDays(1))).isEqualTo(QuoteOfferState.WITHDRAWN);
		assertThat(offer(QuoteOfferStatus.WITHDRAWN).stateAt(UNTIL.plusDays(1))).isEqualTo(QuoteOfferState.WITHDRAWN);
	}

	private static QuoteOffer offer(QuoteOfferStatus status) {
		return new QuoteOffer(1L, 1L, 1L, "key", status, 1, 1, 1, "TON_1", 1, 1, UNTIL, 1L, UNTIL, UNTIL, null, null);
	}
}
