package com.naisa.domain.review.service;

import com.naisa.domain.review.domain.Rating;
import com.naisa.domain.review.domain.ReviewText;

/** 작성자가 보낸 리뷰와 평점 */
public record ReviewInput(int rating, String content) {

	ReviewInput validated() {
		return new ReviewInput(Rating.require(rating), ReviewText.require(content, "리뷰"));
	}
}
