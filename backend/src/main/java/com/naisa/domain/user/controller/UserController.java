package com.naisa.domain.user.controller;

import java.time.LocalDateTime;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.service.UserService;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

	private final UserService userService;
	private final MibtResultService mibtResultService;

	@GetMapping
	public ApiResponse<UserResponse> getMe(@AuthenticationPrincipal NaisaOAuth2User principal) {
		AppUser user = userService.getUser(principal.userId());
		return ApiResponse.ok(toResponse(user));
	}

	@PutMapping
	public ApiResponse<UserResponse> updateMe(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody UpdateUserRequest request) {
		return ApiResponse.ok(toResponse(userService.updateProfile(principal.userId(), request.displayName())));
	}

	@PostMapping("/signup")
	public ApiResponse<UserResponse> completeSignup(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody UpdateUserRequest request) {
		return ApiResponse.ok(toResponse(userService.completeSignup(principal.userId(), request.displayName())));
	}

	private UserResponse toResponse(AppUser user) {
		MibtResult latest = mibtResultService.findLatest(user.getId(), user.getLatestMibtResultId()).orElse(null);
		return UserResponse.from(user, latest);
	}

	public record UpdateUserRequest(
		@NotBlank(message = "표시 이름을 입력해 주세요.")
		@Size(max = 60, message = "표시 이름은 60자 이하여야 합니다.")
		String displayName) {
	}

	/** `role`은 서비스 계정 역할(USER·PARTNER·ADMIN)이다. 화면 안내용이며 권한은 서버가 요청마다 다시 확인한다. */
	public record UserResponse(Long id, String displayName, String email, boolean signupCompleted, String role,
		String provider, LocalDateTime createdAt, String mibtOnboardingStatus, LatestMibtResult latestMibtResult) {

		static UserResponse from(AppUser user, MibtResult latest) {
			return new UserResponse(user.getId(), user.getDisplayName(), user.getEmail(),
				user.isSignupCompleted(), user.getRole().name(), user.getDemoLoginId() != null ? "DEMO" : user.getLoginId() != null ? "LOCAL" : "KAKAO", user.getCreatedAt(),
				user.getMibtOnboardingStatus().name(),
				latest == null ? null : new LatestMibtResult(latest.getId(), latest.getResultType(), latest.getCompletedAt()));
		}
	}

	public record LatestMibtResult(Long id, String type, LocalDateTime completedAt) {
	}
}
