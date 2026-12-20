package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.QuoteOfferState;

/** 관리자 견적 제출 목록의 한 줄. {@code state}는 조회 시각으로 계산하며 업체 연락처·철회 사유는 담지 않는다. */
public record AdminOfferSummary(Long id, Long requestId, Long companyId, String companyName, QuoteOfferState state,
	int revision, long totalWon, LocalDateTime validUntil, LocalDateTime submittedAt, LocalDateTime updatedAt,
	LocalDateTime withdrawnAt) {
}
