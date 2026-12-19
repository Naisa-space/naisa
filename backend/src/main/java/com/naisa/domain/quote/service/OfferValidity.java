package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 업체 견적의 유효기간. 업체는 한국 날짜로 정하고 그날 23:59:59(KST)까지 유효하다.
 * 요청의 모집 마감(closesAt)과 별개라, 모집이 끝나도 유효기간이 남은 견적은 유효하다.
 */
final class OfferValidity {

	private static final LocalTime LAST_SECOND = LocalTime.of(23, 59, 59);

	private OfferValidity() {
	}

	/** 오늘부터 이사일까지 고를 수 있다. 저장할 UTC 시각을 돌려준다. */
	static LocalDateTime untilUtc(LocalDate date, LocalDate today, LocalDate moveDate) {
		if (date == null) throw new BusinessException(ErrorCode.OFFER_VALIDITY_INVALID, "견적 유효기간을 골라 주세요.");
		if (date.isBefore(today) || date.isAfter(moveDate)) {
			throw new BusinessException(ErrorCode.OFFER_VALIDITY_INVALID);
		}
		return date.atTime(LAST_SECOND).atZone(QuoteSchedule.KST).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
	}

	static LocalDate toDate(LocalDateTime untilUtc) {
		return untilUtc.atZone(ZoneOffset.UTC).withZoneSameInstant(QuoteSchedule.KST).toLocalDate();
	}
}
