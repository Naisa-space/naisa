package com.naisa.domain.quote.domain;

import java.time.LocalDateTime;

/**
 * 업체가 요청 하나에 낸 견적. 요청·업체마다 한 행이며(UK), 수정하면 같은 행의 {@code revision}이 오른다.
 * 금액은 원, 시각은 UTC다.
 */
public record QuoteOffer(
	Long id,
	Long requestId,
	Long companyId,
	String submitKey,
	QuoteOfferStatus status,
	int revision,
	long baseWon,
	long totalWon,
	String vehicleSize,
	int vehicleCount,
	int crewCount,
	LocalDateTime validUntil,
	Long submittedBy,
	LocalDateTime submittedAt,
	LocalDateTime updatedAt,
	LocalDateTime withdrawnAt,
	String withdrawReason) {

	/** 유효기간의 마지막 순간까지는 유효하다. */
	public QuoteOfferState stateAt(LocalDateTime now) {
		return switch (status) {
			case MATCHED -> QuoteOfferState.MATCHED;
			case CLOSED -> QuoteOfferState.CLOSED;
			case WITHDRAWN -> QuoteOfferState.WITHDRAWN;
			case SUBMITTED -> now.isAfter(validUntil) ? QuoteOfferState.EXPIRED : QuoteOfferState.VALID;
		};
	}
}
