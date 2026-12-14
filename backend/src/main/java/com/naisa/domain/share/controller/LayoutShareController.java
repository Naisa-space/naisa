package com.naisa.domain.share.controller;

import java.time.Duration;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.share.service.LayoutShareService;
import com.naisa.domain.share.service.LayoutShareService.IssuedShare;
import com.naisa.domain.share.service.LayoutShareService.ShareStatus;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects/{projectId}/layout-shares")
@RequiredArgsConstructor
@Validated
public class LayoutShareController {

	private final LayoutShareService shareService;

	@GetMapping("/latest")
	public ApiResponse<ShareStatus> getLatest(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(shareService.getLatest(projectId, principal.userId()));
	}

	@PostMapping
	public ApiResponse<IssuedShare> issue(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @Valid @RequestBody IssueShareRequest request) {
		Duration ttl = request.expiresInDays() == null ? null : Duration.ofDays(request.expiresInDays());
		return ApiResponse.ok(shareService.issue(projectId, request.versionId(), principal.userId(), ttl));
	}

	@DeleteMapping("/{shareId}")
	public ApiResponse<Void> revoke(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long shareId) {
		shareService.revoke(projectId, shareId, principal.userId());
		return ApiResponse.ok();
	}

	@PostMapping("/{shareId}/reissue")
	public ApiResponse<IssuedShare> reissue(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long shareId,
		@Valid @RequestBody(required = false) ReissueShareRequest request) {
		Integer days = request == null ? null : request.expiresInDays();
		return ApiResponse.ok(shareService.reissue(projectId, shareId, principal.userId(),
			days == null ? null : Duration.ofDays(days)));
	}

	public record IssueShareRequest(@NotNull @Positive Long versionId,
		@Min(1) @Max(30) Integer expiresInDays) {
	}

	public record ReissueShareRequest(@Min(1) @Max(30) Integer expiresInDays) {
	}
}
