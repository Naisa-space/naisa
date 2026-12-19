package com.naisa.domain.quote.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.service.MatchPage;
import com.naisa.domain.quote.service.MatchSort;
import com.naisa.domain.quote.service.MatchSummary;
import com.naisa.domain.quote.service.MatchView;
import com.naisa.domain.quote.service.PartnerMatchService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 업체가 받은 매칭. 업체는 로그인한 회원으로 정하며 업체 ID를 받지 않는다. */
@RestController
@RequestMapping("/api/partner/matches")
@RequiredArgsConstructor
@Validated
public class PartnerMatchController {

	private final PartnerMatchService matchService;

	/** state는 여러 개 줄 수 있고 비우면 전체다. sort: RECENT(기본)·MOVE_DATE */
	@GetMapping
	public ApiResponse<MatchPage<MatchSummary>> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) List<MatchState> state, @RequestParam(defaultValue = "RECENT") MatchSort sort,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(matchService.list(principal.userId(), state, sort, page, size));
	}

	@GetMapping("/{matchId}")
	public ApiResponse<MatchView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.get(principal.userId(), matchId));
	}
}
