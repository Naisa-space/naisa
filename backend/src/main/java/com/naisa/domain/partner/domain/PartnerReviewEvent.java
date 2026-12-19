package com.naisa.domain.partner.domain;

import java.time.LocalDateTime;

/** 업체 가입 검토 이력 한 건. 신청자가 제출하거나 관리자가 승인·반려할 때마다 쌓인다. */
public record PartnerReviewEvent(Long id, Long companyId, Type eventType, Long actorId, String reason,
	LocalDateTime createdAt) {

	public enum Type {
		SUBMITTED,
		APPROVED,
		REJECTED
	}
}
