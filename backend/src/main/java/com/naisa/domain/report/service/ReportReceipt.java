package com.naisa.domain.report.service;

import java.time.LocalDateTime;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;

/** 신고한 회원에게 주는 접수 결과. 신고된 회원의 ID는 담지 않는다. */
public record ReportReceipt(Long id, ReportTargetType targetType, ReportReason reason, ReportStatus status,
	LocalDateTime createdAt) {

	static ReportReceipt of(ServiceReport report) {
		return new ReportReceipt(report.id(), report.targetType(), report.reason(), report.status(), report.createdAt());
	}
}
