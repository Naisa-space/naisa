package com.naisa.domain.quote.service;

/** 매칭한 이사의 일정과 조건. 게시할 때 고정한 요청 내용이며 주소는 시·도까지만 담는다. */
public record MatchMove(String fromRegion, String toRegion, QuoteSiteCondition originCondition,
	QuoteSiteCondition destinationCondition, QuoteSchedule schedule, QuoteServiceSelection services, String memo,
	boolean includeInventory, boolean attachLayout) {

	static MatchMove of(QuoteRequestView request) {
		return new MatchMove(request.origin().regionCode(), request.destination().regionCode(), request.originCondition(),
			request.destinationCondition(), request.schedule(), request.services(), request.memo(),
			request.includeInventory(), request.attachLayout());
	}
}
