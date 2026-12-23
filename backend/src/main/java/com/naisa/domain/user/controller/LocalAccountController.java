package com.naisa.domain.user.controller;

import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.user.service.LocalAccountService;
import com.naisa.domain.user.service.TokenService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.AuthCookieService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 아이디·비밀번호 가입과 로그인(#169). 성공하면 시연 로그인과 같이 Access Token과 Refresh 쿠키를 준다. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class LocalAccountController {

	private final LocalAccountService accounts;
	private final AuthCookieService cookies;

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<AuthController.TokenResponse> signup(@Valid @RequestBody Credentials request,
		HttpServletResponse response) {
		return issue(accounts.signup(request.loginId(), request.password()), response);
	}

	@PostMapping("/login")
	public ApiResponse<AuthController.TokenResponse> login(@Valid @RequestBody Credentials request,
		HttpServletResponse response) {
		return issue(accounts.login(request.loginId(), request.password()), response);
	}

	private ApiResponse<AuthController.TokenResponse> issue(TokenService.TokenPair pair, HttpServletResponse response) {
		cookies.writeRefresh(response, pair.refreshToken(), Duration.between(Instant.now(), pair.refreshExpiresAt()));
		cookies.clearAccessHandoff(response);
		response.setHeader("Cache-Control", "no-store");
		return ApiResponse.ok(AuthController.TokenResponse.from(pair));
	}

	public record Credentials(@NotBlank @Size(max = 60) String loginId, @NotBlank @Size(max = 72) String password) {
	}
}
