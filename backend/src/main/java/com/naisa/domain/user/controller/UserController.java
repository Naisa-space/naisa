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

	@GetMapping
	public ApiResponse<UserResponse> getMe(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(UserResponse.from(userService.getUser(principal.userId())));
	}

	@PutMapping
	public ApiResponse<UserResponse> updateMe(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody UpdateUserRequest request) {
		return ApiResponse.ok(UserResponse.from(userService.updateProfile(principal.userId(), request.displayName())));
	}

	@PostMapping("/signup")
	public ApiResponse<UserResponse> completeSignup(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody UpdateUserRequest request) {
		return ApiResponse.ok(UserResponse.from(userService.completeSignup(principal.userId(), request.displayName())));
	}

	public record UpdateUserRequest(
		@NotBlank(message = "표시 이름을 입력해 주세요.")
		@Size(max = 60, message = "표시 이름은 60자 이하여야 합니다.")
		String displayName) {
	}

	public record UserResponse(Long id, String displayName, String email, boolean signupCompleted,
		String provider, LocalDateTime createdAt) {

		static UserResponse from(AppUser user) {
			return new UserResponse(user.getId(), user.getDisplayName(), user.getEmail(),
				user.isSignupCompleted(), "KAKAO", user.getCreatedAt());
		}
	}
}
