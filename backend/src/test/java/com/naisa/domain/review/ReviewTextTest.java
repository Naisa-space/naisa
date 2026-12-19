package com.naisa.domain.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.naisa.domain.review.domain.ReviewText;
import com.naisa.global.exception.BusinessException;

class ReviewTextTest {

	@Test
	void trimsAndKeepsPlainText() {
		assertThat(ReviewText.require("  <b>친절</b>\r\n좋아요 ", "리뷰")).isEqualTo("<b>친절</b>\n좋아요");
		assertThat(ReviewText.require("가".repeat(1000), "리뷰")).hasSize(1000);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", " \n\t" })
	void rejectsBlank(String value) {
		assertThatThrownBy(() -> ReviewText.require(value, "리뷰")).isInstanceOf(BusinessException.class);
	}

	@Test
	void rejectsTooLong() {
		assertThatThrownBy(() -> ReviewText.require("가".repeat(1001), "리뷰")).isInstanceOf(BusinessException.class);
	}
}
