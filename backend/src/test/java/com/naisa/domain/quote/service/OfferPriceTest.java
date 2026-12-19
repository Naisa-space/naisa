package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.quote.service.OfferPrice.Line;
import com.naisa.global.exception.BusinessException;

class OfferPriceTest {

	@Test
	void totalAddsBaseDetailsAndFixedExtras() {
		OfferPrice price = new OfferPrice(800_000, List.of(new Line(" 포장 ", 150_000), new Line("분해 조립", 50_000)),
			List.of(new Line("계단 운반", 70_000))).validated();
		assertThat(price.totalWon()).isEqualTo(1_070_000);
		assertThat(price.details().getFirst().name()).isEqualTo("포장");
		price.requireTotal(1_070_000);
		assertThatThrownBy(() -> price.requireTotal(1_000_000)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("1070000");
		assertThat(OfferPrice.of(800_000, price.toCosts())).isEqualTo(price);
	}

	@Test
	void missingLinesCountAsNone() {
		assertThat(new OfferPrice(1, null, null).validated().totalWon()).isEqualTo(1);
	}

	@Test
	void rejectsAmountsAndNamesOutOfRange() {
		assertInvalid(new OfferPrice(0, List.of(), List.of()));
		assertInvalid(new OfferPrice(OfferPrice.MAX_WON + 1, List.of(), List.of()));
		assertInvalid(new OfferPrice(1, List.of(new Line("포장", -1)), List.of()));
		assertInvalid(new OfferPrice(1, List.of(), List.of(new Line("  ", 100))));
		assertInvalid(new OfferPrice(1, Collections.nCopies(OfferPrice.MAX_LINES + 1, new Line("a", 1)), List.of()));
	}

	private static void assertInvalid(OfferPrice price) {
		assertThatThrownBy(price::validated).isInstanceOf(BusinessException.class);
	}
}
