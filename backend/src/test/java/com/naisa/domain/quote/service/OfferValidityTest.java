package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.naisa.global.exception.BusinessException;

class OfferValidityTest {

	static final LocalDate TODAY = LocalDate.of(2027, 1, 5);
	static final LocalDate MOVE = LocalDate.of(2027, 1, 20);

	@Test
	void lastsUntilEndOfKoreanDay() {
		LocalDateTime until = OfferValidity.untilUtc(LocalDate.of(2027, 1, 10), TODAY, MOVE);
		assertThat(until).isEqualTo(LocalDateTime.of(2027, 1, 10, 14, 59, 59));
		assertThat(OfferValidity.toDate(until)).isEqualTo(LocalDate.of(2027, 1, 10));
	}

	@Test
	void allowsTodayThroughMoveDate() {
		OfferValidity.untilUtc(TODAY, TODAY, MOVE);
		OfferValidity.untilUtc(MOVE, TODAY, MOVE);
		for (LocalDate bad : new LocalDate[] {null, TODAY.minusDays(1), MOVE.plusDays(1)}) {
			assertThatThrownBy(() -> OfferValidity.untilUtc(bad, TODAY, MOVE)).isInstanceOf(BusinessException.class);
		}
	}
}
