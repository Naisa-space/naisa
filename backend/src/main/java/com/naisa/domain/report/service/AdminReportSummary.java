package com.naisa.domain.report.service;

import java.time.LocalDateTime;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;

/**
 * 관리자 신고 목록의 한 줄. 신고자·신고된 회원의 이름과 신고 내용은 상세에서만 준다.
 * {@code companyName}은 신고된 업체 또는 리뷰를 받은 업체이고, 회원 신고이거나 리뷰가 지워졌으면 null이다.
 */
public record AdminReportSummary(Long id, ReportTargetType targetType, Long targetId, String companyName,
	ReportReason reason, ReportStatus status, LocalDateTime createdAt, LocalDateTime handledAt) {
}
