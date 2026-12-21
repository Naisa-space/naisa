package com.naisa.domain.mibt.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.service.ProjectMibtService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects/{projectId}/mibt-preference")
@RequiredArgsConstructor
public class ProjectMibtController {
	private final ProjectMibtService projectMibtService;
	private final MibtCatalog catalog;

	@PutMapping
	public ApiResponse<MibtController.ResultResponse> apply(@PathVariable Long projectId,
		@AuthenticationPrincipal NaisaOAuth2User principal, @Valid @RequestBody ApplyRequest request) {
		return ApiResponse.ok(MibtController.ResultResponse.from(
			projectMibtService.apply(projectId, principal.userId(), request.resultId()), catalog));
	}

	@GetMapping
	public ApiResponse<MibtController.ResultResponse> get(@PathVariable Long projectId,
		@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(projectMibtService.findApplied(projectId, principal.userId())
			.map(result -> MibtController.ResultResponse.from(result, catalog)).orElse(null));
	}

	public record ApplyRequest(@NotNull @Positive Long resultId) { }
}
