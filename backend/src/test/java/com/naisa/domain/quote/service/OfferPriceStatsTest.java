package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class OfferPriceStatsTest {

	@Test
	void countsOneSetAndRoundsAverageToWon() {
		assertThat(OfferPriceStats.of(List.of(1_000_000L, 900_000L, 900_001L)))
			.isEqualTo(new OfferPriceStats(3, 900_000L, 1_000_000L, 933_334L));
		assertThat(OfferPriceStats.of(List.of(1L, 2L)).averageWon()).isEqualTo(2);
		assertThat(OfferPriceStats.of(List.of(700_000L))).isEqualTo(new OfferPriceStats(1, 700_000L, 700_000L, 700_000L));
	}

	@Test
	void hasNoPriceWithoutValidOffers() {
		assertThat(OfferPriceStats.of(List.of())).isEqualTo(new OfferPriceStats(0, null, null, null));
	}
}
