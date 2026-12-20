package com.naisa.domain.review.domain;

import java.time.LocalDateTime;

/**
 * 이사를 마친 매칭에 요청자가 남긴 업체 리뷰. 매칭마다 하나다.
 * {@code rating}은 {@link Rating} 범위의 정수다. {@code answer}는 업체의 답변이다.
 * {@code updatedAt}·{@code answerUpdatedAt}은 고친 적이 없으면 null이고, 시각은 모두 UTC다.
 * {@code hiddenAt}이 있으면 관리자가 숨긴 리뷰다. 원본은 그대로 두고 공개 조회와 집계에서만 뺀다.
 */
public record CompanyReview(Long id, Long matchId, Long companyId, Long authorId, int rating, String content,
	String answer, LocalDateTime answeredAt, LocalDateTime answerUpdatedAt, LocalDateTime createdAt, LocalDateTime updatedAt,
	LocalDateTime hiddenAt, String hiddenReason) {

	public boolean hidden() {
		return hiddenAt != null;
	}
}
