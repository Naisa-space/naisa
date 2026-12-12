package com.naisa.global.security;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.security.core.context.SecurityContextHolder;

import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.user.service.TokenService.TokenPair;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

	private final String frontendBaseUrl;
	private final TokenService tokenService;
	private final AuthCookieService cookieService;

	public OAuth2LoginSuccessHandler(@Value("${naisa.frontend-base-url}") String frontendBaseUrl,
		TokenService tokenService, AuthCookieService cookieService) {
		this.frontendBaseUrl = frontendBaseUrl;
		this.tokenService = tokenService;
		this.cookieService = cookieService;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
		Authentication authentication) throws IOException, ServletException {
		try {
			NaisaOAuth2User user = (NaisaOAuth2User) authentication.getPrincipal();
			TokenPair pair = tokenService.issue(user.userId());
			java.time.Duration refreshMaxAge = java.time.Duration.between(
				java.time.Instant.now(), pair.refreshExpiresAt());
			cookieService.writeRefresh(response, pair.refreshToken(), refreshMaxAge);
			cookieService.writeAccessHandoff(response, pair.accessToken());
			response.sendRedirect(frontendBaseUrl + "/auth/callback?status=success");
		}
		finally {
			if (request.getSession(false) != null) request.getSession(false).invalidate();
			SecurityContextHolder.clearContext();
		}
	}
}
