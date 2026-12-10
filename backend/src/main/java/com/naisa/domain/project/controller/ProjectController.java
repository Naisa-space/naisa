package com.naisa.domain.project.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

	private final ProjectService projectService;

	@PostMapping
	public ApiResponse<ProjectResponse> createProject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody CreateProjectRequest request) {
		return ApiResponse.ok(ProjectResponse.from(projectService.createProject(
			principal.userId(), request.name(), request.moveDate(), request.createKey())));
	}

	public record CreateProjectRequest(
		@NotBlank(message = "프로젝트 이름을 입력해 주세요.")
		@Size(max = 100, message = "프로젝트 이름은 100자 이하여야 합니다.")
		String name,
		@NotNull(message = "이사 예정일을 입력해 주세요.")
		LocalDate moveDate,
		@NotBlank(message = "프로젝트 생성 키를 입력해 주세요.")
		@Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
			message = "프로젝트 생성 키는 UUID 형식이어야 합니다.")
		String createKey) {
	}

	public record ProjectResponse(
		Long id,
		Long workspaceId,
		String name,
		LocalDate moveDate,
		ProjectRole role,
		OwnerResponse owner,
		long participantCount,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

		static ProjectResponse from(ProjectDetails project) {
			return new ProjectResponse(project.id(), project.workspaceId(), project.name(), project.moveDate(),
				project.role(), new OwnerResponse(project.ownerId(), project.ownerDisplayName()),
				project.participantCount(), project.createdAt(), project.updatedAt());
		}
	}

	public record OwnerResponse(Long id, String displayName) {
	}
}
