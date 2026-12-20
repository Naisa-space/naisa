package com.naisa.domain.quote.controller;

import java.time.LocalDate;
import java.util.List;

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
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.service.AdminMatchBasis;
import com.naisa.domain.quote.service.AdminMatchDetail;
import com.naisa.domain.quote.service.AdminMatchService;
import com.naisa.domain.quote.service.AdminMatchSummary;
import com.naisa.domain.quote.service.AdminQuoteFilter;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 이사 매칭 현황(조회 전용). 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequestMapping("/api/admin/matches")
@RequiredArgsConstructor
@Validated
public class AdminMatchController {

	private final AdminMatchService matchService;

	/** state는 여러 번 줄 수 있다. from·to는 basis 사건이 일어난 날(한국 날짜, 양 끝 포함) */
	@GetMapping
	public ApiResponse<AdminPage<AdminMatchSummary>> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) List<MatchState> state,
		@RequestParam(defaultValue = "SELECTED") AdminMatchBasis basis,
		@RequestParam(required = false) @Positive Long companyId,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(matchService.list(principal.userId(), state, basis,
			AdminQuoteFilter.of(companyId, q, AdminPeriod.of(from, to)), page, size));
	}

	@GetMapping("/{matchId}")
	public ApiResponse<AdminMatchDetail> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.get(principal.userId(), matchId));
	}
}
