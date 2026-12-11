package com.naisa.domain.member.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.member.domain.InviteLink;
import com.naisa.domain.member.domain.MemberDetails;
import com.naisa.domain.member.service.InviteService;
import com.naisa.domain.member.service.MemberService;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 워크스페이스(프로젝트)의 참여자와 협업자 초대 링크 */
@RestController
@RequestMapping("/api/projects/{projectId}")
@RequiredArgsConstructor
@Validated
public class MemberController {

	private final MemberService memberService;
	private final InviteService inviteService;

	@GetMapping("/members")
	public ApiResponse<List<MemberResponse>> getMembers(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(MemberResponse.from(memberService.getMembers(projectId, principal.userId())));
	}

	@PatchMapping("/members/{userId}")
	public ApiResponse<List<MemberResponse>> changeRole(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long userId,
		@Valid @RequestBody ChangeRoleRequest request) {
		return ApiResponse.ok(MemberResponse.from(
			memberService.changeRole(projectId, principal.userId(), userId, request.role())));
	}

	@DeleteMapping("/members/{userId}")
	public ApiResponse<Void> removeMember(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long userId) {
		memberService.remove(projectId, principal.userId(), userId);
		return ApiResponse.ok();
	}

	/** 링크가 없으면 {@code data}가 없다. */
	@GetMapping("/invite-link")
	public ApiResponse<InviteLinkResponse> getInviteLink(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(inviteService.getLink(projectId, principal.userId())
			.map(InviteLinkResponse::from)
			.orElse(null));
	}

	@PutMapping("/invite-link")
	public ApiResponse<InviteLinkResponse> saveInviteLink(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @Valid @RequestBody SaveInviteLinkRequest request) {
		return ApiResponse.ok(InviteLinkResponse.from(inviteService.saveLink(projectId, principal.userId(),
			request.role(), request.passwordRequired(), request.password())));
	}

	@PostMapping("/invite-link/code")
	public ApiResponse<InviteLinkResponse> renewInviteCode(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(InviteLinkResponse.from(inviteService.renewCode(projectId, principal.userId())));
	}

	@DeleteMapping("/invite-link")
	public ApiResponse<Void> deleteInviteLink(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		inviteService.deleteLink(projectId, principal.userId());
		return ApiResponse.ok();
	}

	public record ChangeRoleRequest(@NotNull(message = "역할을 입력해 주세요.") ProjectRole role) {
	}

	/** @param password 비밀번호를 쓰는데 비워 두면 지금 비밀번호를 그대로 둔다. */
	public record SaveInviteLinkRequest(
		@NotNull(message = "역할을 입력해 주세요.") ProjectRole role,
		boolean passwordRequired,
		String password) {
	}

	public record MemberResponse(Long userId, String displayName, ProjectRole role, LocalDateTime joinedAt) {

		static List<MemberResponse> from(List<MemberDetails> members) {
			return members.stream()
				.map(member -> new MemberResponse(member.userId(), member.displayName(), member.role(),
					member.joinedAt()))
				.toList();
		}
	}

	public record InviteLinkResponse(String code, ProjectRole role, boolean passwordRequired,
		LocalDateTime updatedAt) {

		static InviteLinkResponse from(InviteLink link) {
			return new InviteLinkResponse(link.code(), link.role(), link.passwordRequired(), link.updatedAt());
		}
	}
}
