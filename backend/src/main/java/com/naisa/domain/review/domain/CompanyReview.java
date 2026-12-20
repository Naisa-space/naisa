package com.naisa.domain.review.domain;

import java.time.LocalDateTime;

/**
 * 이사를 마친 매칭에 요청자가 남긴 업체 리뷰. 매칭마다 하나다.
 * {@code rating}은 {@link Rating} 범위의 정수다. {@code answer}는 업체의 답변이다.
 * {@code updatedAt}·{@code answerUpdatedAt}은 고친 적이 없으면 null이고, 시각은 모두 UTC다.
 */
public record CompanyReview(Long id, Long matchId, Long companyId, Long authorId, int rating, String content,
	String answer, LocalDateTime answeredAt, LocalDateTime answerUpdatedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
}
