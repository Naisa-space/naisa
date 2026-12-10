package com.naisa.domain.user.controller;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.global.response.ApiResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	@GetMapping("/csrf")
	public ApiResponse<CsrfResponse> csrf(CsrfToken csrfToken) {
		return ApiResponse.ok(new CsrfResponse(csrfToken.getToken()));
	}

	public record CsrfResponse(String token) {
	}
}
