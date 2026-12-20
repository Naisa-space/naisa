package com.naisa.domain.report.service;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 회원이 보낸 신고. COMPANY·REVIEW는 {@code targetId}, MEMBER는 상대를 만난 {@code matchId}로 대상을 정한다. */
public record ReportInput(ReportTargetType targetType, Long targetId, Long matchId, ReportReason reason, String detail) {

	ReportInput validated() {
		boolean member = targetType == ReportTargetType.MEMBER;
		if ((member ? matchId : targetId) == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, member ? "신고할 매칭을 골라 주세요." : "신고할 대상을 골라 주세요.");
		}
		String text = ReportText.clean(detail);
		if (reason == ReportReason.OTHER && text == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "기타 사유는 내용을 적어 주세요.");
		}
		return new ReportInput(targetType, member ? null : targetId, member ? matchId : null, reason, text);
	}
}
