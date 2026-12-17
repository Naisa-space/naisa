package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.ZoneId;

import com.naisa.domain.quote.domain.PreferredTime;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 이사 예정일과 희망 시간대. 날짜는 한국 날짜(KST)로 본다.
 * 저장할 때는 지난 날짜·1년 넘는 날짜만 막고, 마감을 둘 수 있는 날짜인지는 게시할 때 확인한다.
 */
public record QuoteSchedule(LocalDate moveDate, PreferredTime preferredTime) {

	public static final ZoneId KST = ZoneId.of("Asia/Seoul");

	QuoteSchedule validated() {
		if (moveDate != null) {
			LocalDate today = LocalDate.now(KST);
			if (moveDate.isBefore(today)) {
				throw new BusinessException(ErrorCode.QUOTE_SCHEDULE_INVALID, "지난 날짜는 이사 예정일로 고를 수 없습니다.");
			}
			if (moveDate.isAfter(today.plusYears(1))) {
				throw new BusinessException(ErrorCode.QUOTE_SCHEDULE_INVALID, "이사 예정일은 1년 안으로 골라 주세요.");
			}
		}
		return this;
	}
}
