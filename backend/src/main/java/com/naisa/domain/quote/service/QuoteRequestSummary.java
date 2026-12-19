package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

/** 내 견적 요청 목록의 한 줄. 상세 주소는 담지 않는다. */
public record QuoteRequestSummary(Long id, QuoteRequestStatus status, LocalDate moveDate, String fromRegion,
	String toRegion, String moveType, Long previousRequestId, LocalDateTime publishedAt, LocalDateTime closesAt,
	LocalDateTime cancelledAt, LocalDateTime createdAt, LocalDateTime updatedAt) {

	static QuoteRequestSummary of(QuoteRequest request) {
		return new QuoteRequestSummary(request.getId(), request.getStatus(), request.getMoveDate(),
			request.getFromRegion(), request.getToRegion(), request.getMoveType(), request.getPreviousRequestId(),
			request.getPublishedAt(), request.getClosesAt(), request.getCancelledAt(), request.getCreatedAt(),
			request.getUpdatedAt());
	}
}
