package com.naisa.domain.visit.service;

import java.time.LocalDate;

/** 하루치 방문 집계. 날짜는 한국 날짜다. */
public record DailyVisitStat(LocalDate statDate, int visitorCount, int memberVisitorCount, int newVisitorCount,
	long cumulativeVisitorCount, int signupCount, long cumulativeUserCount) {
}
