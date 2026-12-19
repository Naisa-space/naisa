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
import com.naisa.domain.quote.service.CompanyContact;
import com.naisa.domain.quote.service.MatchPage;
import com.naisa.domain.quote.service.MatchSelection;
import com.naisa.domain.quote.service.MatchSort;
import com.naisa.domain.quote.service.MatchView;
import com.naisa.domain.quote.service.RequesterMatchService;
import com.naisa.domain.quote.service.RequesterMatchSummary;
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

/** 요청자의 업체 선택과 매칭 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Validated
public class RequesterMatchController {

	private final RequesterMatchService matchService;

	/** 업체 선택(OWNER). 같은 selectKey로 다시 보내면 처음 만든 매칭을 돌려준다. */
	@PostMapping("/projects/{projectId}/quote-requests/{requestId}/matches")
	public ApiResponse<MatchView> select(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@Valid @RequestBody SelectRequest request) {
		return ApiResponse.ok(matchService.select(projectId, requestId, principal.userId(), request.toSelection()));
	}

	/** 내 매칭 목록(소유한 프로젝트 전체). state는 여러 개 줄 수 있고 비우면 이력 전체다. */
	@GetMapping("/matches")
	public ApiResponse<MatchPage<RequesterMatchSummary>> listMine(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) List<MatchState> state, @RequestParam(defaultValue = "RECENT") MatchSort sort,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(matchService.listMine(principal.userId(), state, sort, page, size));
	}

	/** 한 프로젝트의 매칭 목록(참여자) */
	@GetMapping("/projects/{projectId}/matches")
	public ApiResponse<MatchPage<RequesterMatchSummary>> listOfProject(
		@AuthenticationPrincipal NaisaOAuth2User principal, @PathVariable @Positive Long projectId,
		@RequestParam(required = false) List<MatchState> state, @RequestParam(defaultValue = "RECENT") MatchSort sort,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(matchService.listOfProject(projectId, principal.userId(), state, sort, page, size));
	}

	@GetMapping("/projects/{projectId}/matches/{matchId}")
	public ApiResponse<MatchView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.get(projectId, matchId, principal.userId()));
	}

	/** 업체 연락처. 확정된 매칭의 OWNER만 */
	@GetMapping("/projects/{projectId}/matches/{matchId}/contact")
	public ApiResponse<CompanyContact> contact(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId) {
		return ApiResponse.ok(matchService.contact(projectId, matchId, principal.userId()));
	}

	/** 확정 전 선택 취소(OWNER). 취소하면 남은 견적에서 다시 고를 수 있다. */
	@PostMapping("/projects/{projectId}/matches/{matchId}/cancel-selection")
	public ApiResponse<MatchView> cancelSelection(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId) {
		return act(principal, projectId, matchId, MatchAction.CANCEL_SELECTION, null);
	}

	/** 확정 뒤 취소 요청(OWNER). 사유가 필요하며 업체가 받아들여야 취소된다. */
	@PostMapping("/projects/{projectId}/matches/{matchId}/cancel-request")
	public ApiResponse<MatchView> requestCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId,
		@Valid @RequestBody ReasonRequest request) {
		return act(principal, projectId, matchId, MatchAction.REQUEST_CANCEL, request.reason());
	}

	@PostMapping("/projects/{projectId}/matches/{matchId}/cancel-request/accept")
	public ApiResponse<MatchView> acceptCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId) {
		return act(principal, projectId, matchId, MatchAction.ACCEPT_CANCEL, null);
	}

	@PostMapping("/projects/{projectId}/matches/{matchId}/cancel-request/reject")
	public ApiResponse<MatchView> rejectCancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId,
		@Valid @RequestBody(required = false) ReasonRequest request) {
		return act(principal, projectId, matchId, MatchAction.REJECT_CANCEL, request == null ? null : request.reason());
	}

	public record ReasonRequest(@Size(max = 255) String reason) {
	}

	private ApiResponse<MatchView> act(NaisaOAuth2User principal, Long projectId, Long matchId, MatchAction action,
		String reason) {
		return ApiResponse.ok(matchService.act(projectId, matchId, principal.userId(), action, reason));
	}

	public record SelectRequest(@NotBlank String selectKey, @NotNull @Positive Long offerId,
		@NotNull @Positive Integer offerRevision, @NotBlank @Size(max = 50) String contactName,
		@NotBlank @Size(max = 20) String contactPhone) {

		MatchSelection toSelection() {
			return new MatchSelection(selectKey, offerId, offerRevision, contactName, contactPhone);
		}
	}
}
