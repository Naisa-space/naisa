package com.naisa.domain.admin.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.admin.service.AdminAuditService;
import com.naisa.domain.admin.service.AdminAuditService.AuditPage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 감사 로그 조회. 대상 종류·ID로 거른다. */
@RestController
@RequiredArgsConstructor
@Validated
public class AdminAuditController {

	private final AdminAuditService auditService;

	@GetMapping("/api/admin/audit-logs")
	public ApiResponse<AuditPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) @Size(max = 32) String targetType,
		@RequestParam(required = false) @Positive Long targetId,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(auditService.list(principal.userId(), targetType, targetId, page, size));
	}
}
