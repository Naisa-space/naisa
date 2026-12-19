package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.quote.service.OfferTerms.Conditional;
import com.naisa.global.exception.BusinessException;

class OfferTermsTest {

	@Test
	void keepsConditionAndSortsServices() {
		OfferTerms terms = new OfferTerms(List.of("FULL_PACKING", "CLEANING", "CLEANING"),
			List.of(new Conditional("사다리차", 120_000, " 엘리베이터를 쓸 수 없을 때 "))).validated();
		assertThat(terms.includedServices()).containsExactly("CLEANING", "FULL_PACKING");
		assertThat(terms.conditionalExtras().getFirst().condition()).isEqualTo("엘리베이터를 쓸 수 없을 때");
		assertThat(OfferTerms.of(terms.includedServices(), terms.toCosts())).isEqualTo(terms);
		assertThat(new OfferTerms(null, null).validated()).isEqualTo(new OfferTerms(List.of(), List.of()));
	}

	@Test
	void rejectsMoveTypeCodesAndMissingConditions() {
		assertInvalid(new OfferTerms(List.of("HOME"), List.of()));
		assertInvalid(new OfferTerms(List.of(), List.of(new Conditional("사다리차", 1, " "))));
		assertInvalid(new OfferTerms(List.of(), List.of(new Conditional("사다리차", 0, "조건"))));
	}

	private static void assertInvalid(OfferTerms terms) {
		assertThatThrownBy(terms::validated).isInstanceOf(BusinessException.class);
	}
}
