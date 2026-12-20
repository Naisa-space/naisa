package com.naisa.domain.review.service;

/**
 * 매칭 하나의 리뷰와 보는 사람이 할 수 있는 일. 아직 쓰지 않았으면 {@code review}가 null이다. 고치고 지우는 일은 작성자만 한다.
 * {@code hidden}이면 관리자가 숨긴 리뷰다. 작성자에게만 본문을 주고 아무도 고치거나 다시 쓸 수 없다.
 */
public record MatchReview(ReviewView review, boolean canWrite, boolean canEdit, boolean hidden) {
}
