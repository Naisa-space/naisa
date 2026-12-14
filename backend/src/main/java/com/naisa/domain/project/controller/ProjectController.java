package com.naisa.domain.project.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;

import com.naisa.domain.project.domain.MoveProject;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectDeletionService;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
@Validated
public class ProjectController {

	private final ProjectService projectService;
	private final ProjectDeletionService projectDeletionService;

	@GetMapping
	public ApiResponse<ProjectPageResponse> getProjects(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		ProjectService.ProjectPage projects = projectService.getProjects(principal.userId(), page, size);
		return ApiResponse.ok(ProjectPageResponse.from(projects));
	}

	@GetMapping("/{projectId}")
	public ApiResponse<ProjectResponse> getProject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(ProjectResponse.from(projectService.getProject(projectId, principal.userId())));
	}

	@PostMapping
	public ApiResponse<ProjectResponse> createProject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody CreateProjectRequest request) {
		return ApiResponse.ok(ProjectResponse.from(projectService.createProject(
			principal.userId(), request.name(), request.moveDate(), request.address(), request.createKey())));
	}

	@PutMapping("/{projectId}")
	public ApiResponse<ProjectResponse> updateProject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId,
		@Valid @RequestBody UpdateProjectRequest request) {
		return ApiResponse.ok(ProjectResponse.from(projectService.updateProject(
			projectId, principal.userId(), request.name(), request.moveDate(), request.address())));
	}

	@DeleteMapping("/{projectId}")
	public ApiResponse<Void> deleteProject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		projectDeletionService.deleteProject(projectId, principal.userId());
		return ApiResponse.ok();
	}

	public record CreateProjectRequest(
		@NotBlank(message = "프로젝트 이름을 입력해 주세요.")
		@Size(max = 100, message = "프로젝트 이름은 100자 이하여야 합니다.")
		String name,
		LocalDate moveDate,
		@Size(max = 255, message = "주소는 255자 이하여야 합니다.")
		String address,
		@NotBlank(message = "프로젝트 생성 키를 입력해 주세요.")
		@Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
			message = "프로젝트 생성 키는 UUID 형식이어야 합니다.")
		String createKey) {
		public CreateProjectRequest {
			name = name == null ? null : name.trim();
			address = address == null || address.isBlank() ? null : address.trim();
		}

		@AssertTrue(message = "이사 예정일은 1000년부터 9999년 사이여야 합니다.")
		public boolean isMoveDateInDatabaseRange() {
			return moveDate == null || MoveProject.isSupportedMoveDate(moveDate);
		}
	}

	public record UpdateProjectRequest(
		@NotBlank(message = "프로젝트 이름을 입력해 주세요.")
		@Size(max = 100, message = "프로젝트 이름은 100자 이하여야 합니다.")
		String name,
		LocalDate moveDate,
		@Size(max = 255, message = "주소는 255자 이하여야 합니다.")
		String address) {
		public UpdateProjectRequest {
			name = name == null ? null : name.trim();
			address = address == null || address.isBlank() ? null : address.trim();
		}

		@AssertTrue(message = "이사 예정일은 1000년부터 9999년 사이여야 합니다.")
		public boolean isMoveDateInDatabaseRange() {
			return moveDate == null || MoveProject.isSupportedMoveDate(moveDate);
		}
	}

	public record ProjectResponse(
		Long id,
		Long workspaceId,
		String name,
		LocalDate moveDate,
		String address,
		ProjectRole role,
		OwnerResponse owner,
		long participantCount,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

		static ProjectResponse from(ProjectDetails project) {
			return new ProjectResponse(project.id(), project.workspaceId(), project.name(), project.moveDate(), project.address(),
				project.role(), new OwnerResponse(project.ownerId(), project.ownerDisplayName()),
				project.participantCount(), project.createdAt(), project.updatedAt());
		}
	}

	public record OwnerResponse(Long id, String displayName) {
	}

	public record ProjectPageResponse(
		List<ProjectResponse> content,
		int page,
		int size,
		long totalElements,
		long totalPages) {

		static ProjectPageResponse from(ProjectService.ProjectPage projects) {
			return new ProjectPageResponse(
				projects.content().stream().map(ProjectResponse::from).toList(),
				projects.page(), projects.size(), projects.totalElements(), projects.totalPages());
		}
	}
}
