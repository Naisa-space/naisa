package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class QuoteDeadlineTest {

	@Test
	void closesAfterSeventyTwoHoursWhenMoveIsFar() {
		LocalDateTime published = LocalDateTime.of(2027, 3, 1, 0, 0);
		assertThat(QuoteDeadline.closesAt(published, LocalDate.of(2027, 3, 20)))
			.isEqualTo(LocalDateTime.of(2027, 3, 4, 0, 0));
	}

	@Test
	void closesTheDayBeforeMoveAtSixPmKstWhenSooner() {
		LocalDateTime published = LocalDateTime.of(2027, 3, 1, 0, 0);
		// 3월 3일 18:00 KST = 3월 3일 09:00 UTC
		assertThat(QuoteDeadline.closesAt(published, LocalDate.of(2027, 3, 4)))
			.isEqualTo(LocalDateTime.of(2027, 3, 3, 9, 0));
	}
}
