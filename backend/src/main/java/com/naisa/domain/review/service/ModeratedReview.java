package com.naisa.domain.review.service;

import java.time.LocalDateTime;

import com.naisa.domain.review.domain.CompanyReview;

/**
 * 신고와 관리자 처리에 쓰는 리뷰. 공개 응답({@link ReviewView})과 달리 작성자와 업체를 함께 담는다.
 * {@code hiddenAt}이 있으면 공개되지 않는 리뷰다.
 */
public record ModeratedReview(Long id, Long companyId, Long authorId, int rating, String content,
	LocalDateTime createdAt, LocalDateTime hiddenAt, String hiddenReason) {

	static ModeratedReview of(CompanyReview review) {
		return new ModeratedReview(review.id(), review.companyId(), review.authorId(), review.rating(), review.content(),
			review.createdAt(), review.hiddenAt(), review.hiddenReason());
	}
}
