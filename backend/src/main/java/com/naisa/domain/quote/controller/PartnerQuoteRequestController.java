package com.naisa.domain.quote.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.service.PartnerQuoteRequestService;
import com.naisa.domain.quote.service.PartnerQuoteRequestService.RequestPage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** 업체가 받은 견적 요청. /api/partner/** 는 승인·이용 중인 PARTNER만 들어온다(SecurityConfig). */
@RestController
@RequestMapping("/api/partner/quote-requests")
@RequiredArgsConstructor
@Validated
public class PartnerQuoteRequestController {

	private final PartnerQuoteRequestService requestService;

	/** 견적을 낼 수 있는 신규 요청(최근 게시 순) */
	@GetMapping
	public ApiResponse<RequestPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(requestService.list(principal.userId(), page, size));
	}
}
