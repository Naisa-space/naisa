package com.naisa.domain.report.domain;

import java.time.LocalDateTime;

/**
 * 회원·이사업체·리뷰 신고 한 건. 시각은 UTC다.
 * {@code targetUserId}는 신고된 회원(업체면 관리 회원, 리뷰면 작성자)이고, {@code matchId}는 회원 신고의 근거가 된 매칭이다.
 * {@code targetSnapshot}은 신고한 순간의 리뷰 본문이다. 작성자가 리뷰를 고치거나 지워도 무엇을 신고했는지 남는다.
 */
public record ServiceReport(Long id, Long reporterId, ReportTargetType targetType, Long targetId, Long targetUserId,
	Long matchId, String targetSnapshot, ReportReason reason, String detail, ReportStatus status, Long handledBy,
	String handleReason, LocalDateTime handledAt, LocalDateTime createdAt) {

	public static final int DETAIL_MAX = 1000;
	public static final int HANDLE_REASON_MAX = 500;
}
