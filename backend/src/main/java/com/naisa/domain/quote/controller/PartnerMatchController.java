package com.naisa.domain.quote.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.service.MatchPage;
import com.naisa.domain.quote.service.MatchSort;
import com.naisa.domain.quote.service.MatchSummary;
import com.naisa.domain.quote.service.MatchView;
import com.naisa.domain.quote.service.PartnerMatchService;
import com.naisa.domain.quote.service.PartnerQuoteLayout;
import com.naisa.domain.quote.service.RequesterContact;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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

	/** 고객 연락처·상세 주소. 확정된 업체만 */
	@GetMapping("/{matchId}/contact")
	public ApiResponse<RequesterContact> contact(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.contact(principal.userId(), matchId));
	}

	/** 현장 배치도(게시할 때 고정한 배치). 확정된 업체만. 첨부하지 않은 요청이면 data가 없다. */
	@GetMapping("/{matchId}/layout")
	public ApiResponse<PartnerQuoteLayout> layout(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.layout(principal.userId(), matchId));
	}

	/** 수락하면 선택 당시 조건으로 확정된다. 이미 수락했으면 그대로 돌려준다. */
	@PostMapping("/{matchId}/accept")
	public ApiResponse<MatchView> accept(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return act(principal, matchId, MatchAction.ACCEPT, null);
	}

	@PostMapping("/{matchId}/reject")
	public ApiResponse<MatchView> reject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId, @Valid @RequestBody(required = false) ReasonRequest request) {
		return act(principal, matchId, MatchAction.REJECT, request);
	}

	/** 확정 뒤 취소 요청. 사유가 필요하며 요청자가 받아들여야 취소된다. */
	@PostMapping("/{matchId}/cancel-request")
	public ApiResponse<MatchView> requestCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId, @Valid @RequestBody ReasonRequest request) {
		return act(principal, matchId, MatchAction.REQUEST_CANCEL, request);
	}

	@PostMapping("/{matchId}/cancel-request/accept")
	public ApiResponse<MatchView> acceptCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return act(principal, matchId, MatchAction.ACCEPT_CANCEL, null);
	}

	@PostMapping("/{matchId}/cancel-request/reject")
	public ApiResponse<MatchView> rejectCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId, @Valid @RequestBody(required = false) ReasonRequest request) {
		return act(principal, matchId, MatchAction.REJECT_CANCEL, request);
	}

	/** 이사 시작. 시작한 뒤에는 취소할 수 없다. */
	@PostMapping("/{matchId}/start")
	public ApiResponse<MatchView> start(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return act(principal, matchId, MatchAction.START, null);
	}

	@PostMapping("/{matchId}/complete")
	public ApiResponse<MatchView> complete(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long matchId) {
		return act(principal, matchId, MatchAction.COMPLETE, null);
	}

	private ApiResponse<MatchView> act(NaisaOAuth2User principal, Long matchId, MatchAction action, ReasonRequest request) {
		return ApiResponse.ok(matchService.act(principal.userId(), matchId, action,
			request == null ? null : request.reason()));
	}

	public record ReasonRequest(@Size(max = 255) String reason) {
	}
}
