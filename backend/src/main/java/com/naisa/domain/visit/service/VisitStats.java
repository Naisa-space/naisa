package com.naisa.domain.visit.service;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 조회 응답. {@code days}는 하루가 끝나 저장된 집계이고, {@code today}는 아직 집계 전인 오늘의 현재 값이다.
 */
public record VisitStats(List<DailyVisitStat> days, Today today) {

	public record Today(LocalDate date, int visitorCount, int memberVisitorCount, long cumulativeVisitorCount) {
	}
}
