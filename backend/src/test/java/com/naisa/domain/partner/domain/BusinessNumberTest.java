package com.naisa.domain.partner.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BusinessNumberTest {

	@Test
	void acceptsValidCheckDigitWithOrWithoutHyphens() {
		assertThat(BusinessNumber.normalize("124-81-00998")).contains("1248100998");
		assertThat(BusinessNumber.normalize(" 2208162517 ")).contains("2208162517");
		assertThat(BusinessNumber.format("1248100998")).isEqualTo("124-81-00998");
	}

	@Test
	void rejectsWrongLengthLettersAndCheckDigit() {
		assertThat(BusinessNumber.normalize("124-81-00997")).isEmpty();
		assertThat(BusinessNumber.normalize("12481009")).isEmpty();
		assertThat(BusinessNumber.normalize("12A8100998")).isEmpty();
		assertThat(BusinessNumber.normalize(null)).isEmpty();
	}
}
