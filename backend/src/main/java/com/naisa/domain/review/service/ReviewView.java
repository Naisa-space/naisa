package com.naisa.domain.review.service;

import java.time.LocalDateTime;

import com.naisa.domain.review.domain.CompanyReview;

/**
 * 리뷰 한 건의 응답. 업체 프로필에서도 같은 형식을 쓰므로 작성자의 이름·연락처와
 * 매칭·프로젝트·이사 지역처럼 누구의 이사인지 알 수 있는 값은 담지 않는다.
 */
public record ReviewView(Long id, int rating, String content, LocalDateTime createdAt, LocalDateTime updatedAt) {

	static ReviewView of(CompanyReview review) {
		return new ReviewView(review.id(), review.rating(), review.content(), review.createdAt(), review.updatedAt());
	}
}
