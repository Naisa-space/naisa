package com.naisa.domain.admin.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 관리자 조회 기간. 양 끝 날짜를 포함하는 한국 날짜이며, 저장된 UTC 시각과는 {@code start <= 시각 < end}로 비교한다.
 * 목록과 통계가 함께 써서 경계가 갈리지 않는다. 비운 쪽은 제한하지 않는다(null).
 */
public record AdminPeriod(LocalDateTime start, LocalDateTime end) {

	public static final ZoneId KST = ZoneId.of("Asia/Seoul");

	public static AdminPeriod of(LocalDate from, LocalDate to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "기간의 시작은 끝보다 늦을 수 없습니다.");
		}
		return new AdminPeriod(from == null ? null : startOfDay(from), to == null ? null : startOfDay(to.plusDays(1)));
	}

	private static LocalDateTime startOfDay(LocalDate date) {
		return date.atStartOfDay(KST).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
	}
}
