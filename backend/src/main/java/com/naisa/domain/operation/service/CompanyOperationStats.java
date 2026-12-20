package com.naisa.domain.operation.service;

/** 업체 하나의 기간 통계. 기준 시각은 {@link OperationStats.Counts}와 같고, 신고는 업체를 대상으로 한 것만 센다. */
public record CompanyOperationStats(Long companyId, String companyName, long offersSubmitted, long matchesConfirmed,
	long matchesCompleted, long matchesCancelled, long reportsReceived, long reportsHandled) {
}
