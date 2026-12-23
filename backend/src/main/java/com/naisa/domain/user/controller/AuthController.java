package com.naisa.domain.user.controller;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.global.response.ApiResponse;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.user.service.UserService;
import com.naisa.domain.user.service.TokenService.TokenPair;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.security.JwtTokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final TokenService tokenService;
	private final JwtTokenService jwtTokenService;
	private final AuthCookieService cookieService;
	private final UserService userService;

	@GetMapping("/csrf")
	public ApiResponse<CsrfResponse> csrf(CsrfToken csrfToken) {
		return ApiResponse.ok(new CsrfResponse(csrfToken.getToken()));
	}

	@PostMapping("/exchange")
	public ApiResponse<TokenResponse> exchange(HttpServletRequest request, HttpServletResponse response) {
		String accessToken = cookieService.read(request, AuthCookieService.ACCESS_HANDOFF_COOKIE);
		JwtTokenService.VerifiedToken verified;
		try {
			verified = jwtTokenService.verifyAccessToken(accessToken);
		}
		catch (JwtTokenService.InvalidJwtException | NullPointerException exception) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		cookieService.clearAccessHandoff(response);
		if (userService.findAccess(verified.userId()).isEmpty()) throw new BusinessException(ErrorCode.UNAUTHORIZED);
		return ApiResponse.ok(new TokenResponse(accessToken, "Bearer",
			jwtTokenService.remainingSeconds(verified)));
	}

	@PostMapping("/refresh")
	public ApiResponse<TokenResponse> refresh(HttpServletRequest request, HttpServletResponse response) {
		String refreshToken = cookieService.read(request, AuthCookieService.REFRESH_COOKIE);
		if (refreshToken == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
		TokenPair pair = tokenService.rotate(refreshToken);
		writeRefreshCookie(response, pair);
		cookieService.clearAccessHandoff(response);
		return ApiResponse.ok(TokenResponse.from(pair));
	}

	@PostMapping("/logout")
	public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
		tokenService.revoke(cookieService.read(request, AuthCookieService.REFRESH_COOKIE));
		if (request.getSession(false) != null) request.getSession(false).invalidate();
		cookieService.clearRefresh(response);
		cookieService.clearAccessHandoff(response);
		return ApiResponse.ok();
	}

	private void writeRefreshCookie(HttpServletResponse response, TokenPair pair) {
		java.time.Duration maxAge = java.time.Duration.between(java.time.Instant.now(), pair.refreshExpiresAt());
		cookieService.writeRefresh(response, pair.refreshToken(), maxAge.isNegative() ? java.time.Duration.ZERO : maxAge);
	}

	public record CsrfResponse(String token) {
	}

	public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
		static TokenResponse from(TokenPair pair) {
			return new TokenResponse(pair.accessToken(), "Bearer", pair.accessExpiresIn());
		}
	}
}
