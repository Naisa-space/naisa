package com.naisa.domain.report.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.review.service.ModeratedReview;

/**
 * 신고 처리에 필요한 내용. 신고자와 신고된 회원은 이름까지만 주고 이메일·연락처는 담지 않는다.
 * {@code reportedContent}는 신고한 순간의 리뷰 본문, {@code review}는 지금 리뷰(지워졌으면 null)다.
 */
public record AdminReportDetail(Long id, ReportTargetType targetType, Long targetId, Party reporter, Party targetUser,
	Company company, ModeratedReview review, String reportedContent, Long matchId, ReportReason reason, String detail,
	ReportStatus status, Party handledBy, String handleReason, LocalDateTime handledAt, LocalDateTime createdAt,
	List<AdminAuditLog> history) {

	public record Party(Long id, String displayName) {
	}

	public record Company(Long id, String name) {
	}
}
