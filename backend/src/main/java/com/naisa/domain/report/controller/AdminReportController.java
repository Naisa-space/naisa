package com.naisa.domain.report.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.domain.report.service.AdminReportBasis;
import com.naisa.domain.report.service.AdminReportDetail;
import com.naisa.domain.report.service.AdminReportService;
import com.naisa.domain.report.service.AdminReportSummary;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 신고 처리. 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Validated
public class AdminReportController {

	private final AdminReportService reportService;

	/** 최근 접수 순. from·to는 basis 시각의 한국 날짜(양 끝 포함) */
	@GetMapping
	public ApiResponse<AdminPage<AdminReportSummary>> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) ReportStatus status,
		@RequestParam(required = false) ReportTargetType targetType,
		@RequestParam(required = false) @Positive Long targetId,
		@RequestParam(defaultValue = "RECEIVED") AdminReportBasis basis,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(reportService.list(principal.userId(),
			new AdminReportService.Filter(status, targetType, targetId, basis, AdminPeriod.of(from, to)), page, size));
	}

	@GetMapping("/{reportId}")
	public ApiResponse<AdminReportDetail> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reportId) {
		return ApiResponse.ok(reportService.get(principal.userId(), reportId));
	}

	/** 조치함(RESOLVED)·기각(DISMISSED). 같은 결과를 다시 보내면 처음 결과를 돌려준다. */
	@PostMapping("/{reportId}/handle")
	public ApiResponse<AdminReportDetail> handle(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reportId, @Valid @RequestBody HandleRequest request) {
		return ApiResponse.ok(reportService.handle(principal.userId(), reportId, request.result(), request.reason()));
	}

	public record HandleRequest(@NotNull ReportStatus result,
		@NotBlank @Size(max = ServiceReport.HANDLE_REASON_MAX) String reason) {
	}
}
