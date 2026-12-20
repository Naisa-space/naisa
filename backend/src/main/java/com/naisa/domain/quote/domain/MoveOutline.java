package com.naisa.domain.quote.domain;

import java.time.LocalDate;

/** 사건에 함께 싣는 이사 개요. 상세 주소 없이 지역 코드와 이사 예정일만 담는다. */
public record MoveOutline(String fromRegion, String toRegion, LocalDate moveDate) {

	public static MoveOutline of(QuoteRequest request) {
		return new MoveOutline(request.getFromRegion(), request.getToRegion(), request.getMoveDate());
	}
}
