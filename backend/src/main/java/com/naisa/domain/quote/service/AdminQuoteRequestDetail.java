package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.QuoteRequestStatus;

/**
 * 관리자가 보는 견적 요청의 조건과 받은 견적. 현황 확인용이라 요청자·주소·연락처·요청 사항·첨부 내용은 담지 않는다.
 */
public record AdminQuoteRequestDetail(Long id, QuoteRequestStatus status, Long previousRequestId, String fromRegion,
	String toRegion, QuoteSiteCondition originCondition, QuoteSiteCondition destinationCondition, QuoteSchedule schedule,
	QuoteServiceSelection services, boolean includeInventory, boolean attachLayout, LocalDateTime publishedAt,
	LocalDateTime closesAt, LocalDateTime cancelledAt, List<AdminOfferSummary> offers) {

	static AdminQuoteRequestDetail of(QuoteRequestView request, List<AdminOfferSummary> offers) {
		return new AdminQuoteRequestDetail(request.id(), request.status(), request.previousRequestId(),
			request.origin().regionCode(), request.destination().regionCode(), request.originCondition(),
			request.destinationCondition(), request.schedule(), request.services(), request.includeInventory(),
			request.attachLayout(), request.publishedAt(), request.closesAt(), request.cancelledAt(), offers);
	}
}
