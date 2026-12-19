package com.naisa.domain.review.service;

import com.naisa.domain.review.domain.ReviewText;

/** 작성자가 보낸 리뷰 */
public record ReviewInput(String content) {

	ReviewInput validated() {
		return new ReviewInput(ReviewText.require(content, "리뷰"));
	}
}
