package com.naisa.domain.workspace.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.workspace.domain.LayoutVersion;
import com.naisa.domain.workspace.service.VersionService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 워크스페이스(프로젝트)의 버전 기록 */
@RestController
@RequestMapping("/api/projects/{projectId}/versions")
@RequiredArgsConstructor
@Validated
public class VersionController {

	private final VersionService versionService;

	/** 최근 버전부터. 페이지는 담지 않는다. */
	@GetMapping
	public ApiResponse<List<VersionResponse>> getVersions(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(versionService.getVersions(projectId, principal.userId()).stream()
			.map(VersionResponse::from)
			.toList());
	}

	@GetMapping("/{versionId}")
	public ApiResponse<VersionPagesResponse> getVersion(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long versionId) {
		VersionService.VersionPages found = versionService.getVersion(projectId, versionId, principal.userId());
		return ApiResponse.ok(new VersionPagesResponse(VersionResponse.from(found.version()), found.pages()));
	}

	/** 본문이 없거나 이름이 비었으면 자동 버전이다. */
	@PostMapping
	public ApiResponse<VersionResponse> saveVersion(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @RequestBody(required = false) SaveVersionRequest request) {
		String name = request == null ? null : request.name();
		return ApiResponse.ok(VersionResponse.from(versionService.save(projectId, principal.userId(), name)));
	}

	public record SaveVersionRequest(String name) {
	}

	public record SavedBy(Long id, String displayName) {
	}

	/** @param name 자동 버전이면 {@code null} */
	public record VersionResponse(Long id, Integer versionNo, String name, Long throughSeq, Integer pageCount,
		SavedBy savedBy, LocalDateTime createdAt) {

		static VersionResponse from(LayoutVersion version) {
			return new VersionResponse(version.id(), version.versionNo(), version.name(), version.throughSeq(),
				version.pageCount(), new SavedBy(version.savedById(), version.savedByName()), version.createdAt());
		}
	}

	public record VersionPagesResponse(VersionResponse version, JsonNode pages) {
	}
}
