package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.naisa.domain.quote.domain.QuoteOfferState;

class ReceivedOfferSortTest {

	private static ReceivedOfferSummary offer(long id, long total, int submittedHour, Double rating) {
		LocalDateTime at = LocalDateTime.of(2026, 12, 19, submittedHour, 0);
		return new ReceivedOfferSummary(id, new OfferCompany("업체" + id, rating), QuoteOfferState.VALID, false, total, 0, List.of(),
			null, null, null, at, at);
	}

	private static List<Long> sorted(ReceivedOfferSort sort, ReceivedOfferSummary... offers) {
		return Stream.of(offers).sorted(sort.order()).map(ReceivedOfferSummary::id).toList();
	}

	@Test
	void sortsByPriceThenEarlierSubmissionThenId() {
		assertThat(sorted(ReceivedOfferSort.PRICE, offer(4, 100, 2, null), offer(3, 100, 2, null), offer(2, 100, 1, null),
			offer(1, 200, 0, null))).containsExactly(2L, 3L, 4L, 1L);
	}

	@Test
	void sortsByLatestSubmissionThenPrice() {
		assertThat(sorted(ReceivedOfferSort.SUBMITTED, offer(1, 100, 1, null), offer(2, 300, 3, null), offer(3, 200, 3, null)))
			.containsExactly(3L, 2L, 1L);
	}

	@Test
	void putsCompaniesWithoutRatingLast() {
		assertThat(sorted(ReceivedOfferSort.RATING, offer(1, 100, 1, null), offer(2, 300, 1, 4.0), offer(3, 200, 1, 4.5),
			offer(4, 50, 1, null))).containsExactly(3L, 2L, 4L, 1L);
	}
}
