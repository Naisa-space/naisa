package com.naisa.domain.report.service;

/** 관리자 신고 목록의 기간 기준. 운영 통계의 신고 접수·처리 수와 같은 집합이다. */
public enum AdminReportBasis {
	/** 접수한 시각(모든 신고) */
	RECEIVED,
	/** 처리한 시각(조치·기각한 신고) */
	HANDLED
}
