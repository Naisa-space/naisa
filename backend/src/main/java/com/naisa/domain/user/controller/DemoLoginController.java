package com.naisa.domain.user.controller;

import com.naisa.domain.user.service.DemoLoginService;
import com.naisa.global.config.DemoMode;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.AuthCookieService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/demo")
@RequiredArgsConstructor
@DemoMode
public class DemoLoginController {

	private final DemoLoginService loginService;
	private final AuthCookieService cookies;

	@GetMapping
	public ApiResponse<Boolean> available(HttpServletResponse response) {
		response.setHeader("Cache-Control", "no-store");
		return ApiResponse.ok(true);
	}

	@PostMapping
	public ApiResponse<AuthController.TokenResponse> login(@Valid @RequestBody LoginRequest request,
		HttpServletResponse response) {
		var pair = loginService.login(request.loginId(), request.password());
		cookies.writeRefresh(response, pair.refreshToken(),
			java.time.Duration.between(java.time.Instant.now(), pair.refreshExpiresAt()));
		cookies.clearAccessHandoff(response);
		response.setHeader("Cache-Control", "no-store");
		return ApiResponse.ok(AuthController.TokenResponse.from(pair));
	}

	public record LoginRequest(@NotBlank @Size(max = 60) String loginId,
		@NotBlank @Size(max = 72) String password) { }
}
