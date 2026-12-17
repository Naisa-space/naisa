package com.naisa.domain.partner.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.service.PartnerReviewService;
import com.naisa.domain.partner.service.PartnerReviewService.Dashboard;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import lombok.RequiredArgsConstructor;

/** 관리자 대시보드. 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequiredArgsConstructor
public class AdminDashboardController {

	private final PartnerReviewService reviewService;

	@GetMapping("/api/admin/dashboard")
	public ApiResponse<Dashboard> dashboard(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(reviewService.dashboard(principal.userId()));
	}
}
