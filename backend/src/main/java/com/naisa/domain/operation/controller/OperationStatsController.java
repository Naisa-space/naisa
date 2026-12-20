package com.naisa.domain.operation.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.operation.service.CompanyOperationStats;
import com.naisa.domain.operation.service.OperationStats;
import com.naisa.domain.operation.service.OperationStatsService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 운영 통계. from·to는 한국 날짜(양 끝 포함)이고 비우면 오늘까지 30일이다. */
@RestController
@RequestMapping("/api/admin/operation-stats")
@RequiredArgsConstructor
@Validated
public class OperationStatsController {

	private final OperationStatsService statsService;

	@GetMapping
	public ApiResponse<OperationStats> overview(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return ApiResponse.ok(statsService.overview(principal.userId(), from, to));
	}

	@GetMapping("/companies")
	public ApiResponse<AdminPage<CompanyOperationStats>> companies(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(statsService.companies(principal.userId(), from, to, q, page, size));
	}
}
