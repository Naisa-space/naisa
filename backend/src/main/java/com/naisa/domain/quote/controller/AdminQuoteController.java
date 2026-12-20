package com.naisa.domain.quote.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.service.AdminOfferSummary;
import com.naisa.domain.quote.service.AdminQuoteFilter;
import com.naisa.domain.quote.service.AdminQuoteRequestDetail;
import com.naisa.domain.quote.service.AdminQuoteRequestSummary;
import com.naisa.domain.quote.service.AdminQuoteService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 견적 요청·제출 현황(조회 전용). 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Validated
public class AdminQuoteController {

	private final AdminQuoteService quoteService;

	/** from·to는 게시일(한국 날짜, 양 끝 포함) */
	@GetMapping("/quote-requests")
	public ApiResponse<AdminPage<AdminQuoteRequestSummary>> requests(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) QuoteRequestStatus status,
		@RequestParam(required = false) @Positive Long companyId,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(quoteService.requests(principal.userId(), status,
			AdminQuoteFilter.of(companyId, q, AdminPeriod.of(from, to)), page, size));
	}

	@GetMapping("/quote-requests/{requestId}")
	public ApiResponse<AdminQuoteRequestDetail> request(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long requestId) {
		return ApiResponse.ok(quoteService.request(principal.userId(), requestId));
	}

	/** from·to는 처음 제출한 날(한국 날짜, 양 끝 포함) */
	@GetMapping("/quote-offers")
	public ApiResponse<AdminPage<AdminOfferSummary>> offers(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) QuoteOfferState state,
		@RequestParam(required = false) @Positive Long companyId,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(quoteService.offers(principal.userId(), state,
			AdminQuoteFilter.of(companyId, q, AdminPeriod.of(from, to)), page, size));
	}
}
