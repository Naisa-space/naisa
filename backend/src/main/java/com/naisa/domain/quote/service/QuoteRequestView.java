package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

/** 프로젝트 참여자가 보는 견적 요청. 상세 주소·연락처는 업체에 공개하지 않는다(이후 단계 열람 정책). */
public record QuoteRequestView(
	Long id,
	Long projectId,
	Long createdBy,
	QuoteRequestStatus status,
	Long previousRequestId,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {

	static QuoteRequestView of(QuoteRequest request) {
		return new QuoteRequestView(request.getId(), request.getProjectId(), request.getCreatedBy(),
			request.getStatus(), request.getPreviousRequestId(), request.getCreatedAt(), request.getUpdatedAt());
	}
}
