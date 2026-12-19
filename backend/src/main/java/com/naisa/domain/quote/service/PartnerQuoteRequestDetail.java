package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

/**
 * 대상 업체가 보는 요청 상세. 매칭 전이므로 지역 코드까지만 주고 주소·상세 주소·연락처와
 * 프로젝트·작성자 ID, 저장 버전 ID 같은 내부 정보는 담지 않는다.
 */
public record PartnerQuoteRequestDetail(
	Long id,
	QuoteRequestStatus status,
	String fromRegion,
	String toRegion,
	QuoteSiteCondition originCondition,
	QuoteSiteCondition destinationCondition,
	QuoteSchedule schedule,
	QuoteServiceSelection services,
	String memo,
	boolean includeInventory,
	boolean attachLayout,
	LocalDateTime publishedAt,
	LocalDateTime closesAt,
	MyOffer myOffer) {

	/** 이 업체가 이미 낸 견적. 없으면 null */
	public record MyOffer(Long id, QuoteOfferState state) {
	}

	static PartnerQuoteRequestDetail of(QuoteRequestView view, QuoteRequestStatus status, MyOffer myOffer) {
		return new PartnerQuoteRequestDetail(view.id(), status, view.origin().regionCode(),
			view.destination().regionCode(), view.originCondition(), view.destinationCondition(), view.schedule(),
			view.services(), view.memo(), view.includeInventory(), view.attachLayout(), view.publishedAt(),
			view.closesAt(), myOffer);
	}
}
