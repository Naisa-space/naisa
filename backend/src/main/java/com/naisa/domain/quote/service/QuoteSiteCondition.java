package com.naisa.domain.quote.service;

import com.naisa.domain.quote.domain.ParkingCondition;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 출발지·도착지 작업 환경. 층수(지하는 음수, 0층 없음), 엘리베이터 사용 여부, 주차 조건 */
public record QuoteSiteCondition(Integer floor, Boolean elevator, ParkingCondition parking) {

	public static final int MIN_FLOOR = -5;
	public static final int MAX_FLOOR = 99;

	QuoteSiteCondition validated() {
		if (floor != null && (floor == 0 || floor < MIN_FLOOR || floor > MAX_FLOOR)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "층수는 지하 5층(-5)부터 99층까지, 0을 뺀 값이어야 합니다.");
		}
		return this;
	}
}
