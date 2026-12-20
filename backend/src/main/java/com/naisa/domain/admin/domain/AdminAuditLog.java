package com.naisa.domain.admin.domain;

import java.time.LocalDateTime;

/**
 * 관리자 작업 한 건. 누가(관리자) 무엇을(대상) 어떻게(작업) 바꿨는지와 바뀌기 전·후 상태와 역할, 사유를 남긴다.
 * 증빙 파일 내용·저장 위치·인증 토큰은 담지 않는다.
 */
public record AdminAuditLog(
	Long id,
	Long adminId,
	Action action,
	String targetType,
	Long targetId,
	Long targetUserId,
	String beforeState,
	String afterState,
	String beforeRole,
	String afterRole,
	String reason,
	LocalDateTime createdAt) {

	public static final String TARGET_PARTNER = "PARTNER_COMPANY";
	public static final String TARGET_REPORT = "REPORT";
	public static final String TARGET_REVIEW = "REVIEW";

	public enum Action {
		PARTNER_APPROVE,
		PARTNER_REJECT,
		PARTNER_SUSPEND,
		PARTNER_RESUME,
		REPORT_RESOLVE,
		REPORT_DISMISS,
		REVIEW_HIDE
	}
}
