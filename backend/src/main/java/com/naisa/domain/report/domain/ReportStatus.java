package com.naisa.domain.report.domain;

/**
 * 신고 처리 상태. 처리한 신고는 다시 열거나 결과를 바꾸지 않는다.
 *
 * <pre>
 * RECEIVED ──조치함──▶ RESOLVED
 *     └──────기각──▶ DISMISSED
 * </pre>
 */
public enum ReportStatus {
	RECEIVED,
	/** 신고가 타당해 조치했다 */
	RESOLVED,
	/** 조치할 내용이 없어 기각했다 */
	DISMISSED
}
