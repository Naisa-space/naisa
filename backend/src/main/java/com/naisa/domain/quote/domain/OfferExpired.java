package com.naisa.domain.quote.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 견적 하나의 유효기간이 지났다. 요청 마감과는 따로 일어난다. 만료는 저장하지 않고 찾을 때마다 알리므로
 * 받는 쪽은 견적 ID와 유효기간으로 중복을 거른다. 업체가 유효기간을 늘렸다가 다시 지나면 새 만료다.
 */
public record OfferExpired(Long offerId, Long requestId, Long projectId, Long companyId, LocalDateTime validUntil,
	String fromRegion, String toRegion, LocalDate moveDate) {

	public MoveOutline move() {
		return new MoveOutline(fromRegion, toRegion, moveDate);
	}
}
