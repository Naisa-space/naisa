package com.naisa.domain.review.service;

/** 매칭 하나의 리뷰와 보는 사람이 할 수 있는 일. 아직 쓰지 않았으면 {@code review}가 null이다. */
public record MatchReview(ReviewView review, boolean canWrite) {
}
