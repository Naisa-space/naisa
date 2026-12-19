package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.QuoteRequestStatus;

/**
 * 요청이 받은 견적. 요청의 모집 상태({@code requestStatus})와 견적마다의 {@code state}는 다른 값이다.
 * {@code stats}는 목록의 {@code VALID} 견적만으로 같은 시각에 계산한다.
 */
public record ReceivedOfferList(QuoteRequestStatus requestStatus, LocalDateTime closesAt, OfferStateCounts stateCounts,
	OfferPriceStats stats,
	List<ReceivedOfferSummary> offers) {
}
