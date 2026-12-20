package com.naisa.domain.report.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.domain.report.service.ReportInput;
import com.naisa.domain.report.service.ReportReceipt;
import com.naisa.domain.report.service.ReportService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 신고 접수(가입을 마친 회원). 신고자는 인증 정보에서 정한다. */
@RestController
@RequiredArgsConstructor
public class ReportController {

	private final ReportService reportService;

	@PostMapping("/api/reports")
	public ApiResponse<ReportReceipt> submit(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody ReportRequest request) {
		return ApiResponse.ok(reportService.submit(principal.userId(), new ReportInput(request.targetType(),
			request.targetId(), request.matchId(), request.reason(), request.detail())));
	}

	/** COMPANY·REVIEW는 targetId, MEMBER는 matchId가 필요하다. */
	public record ReportRequest(@NotNull ReportTargetType targetType, @Positive Long targetId, @Positive Long matchId,
		@NotNull ReportReason reason, @Size(max = ServiceReport.DETAIL_MAX) String detail) {
	}
}
