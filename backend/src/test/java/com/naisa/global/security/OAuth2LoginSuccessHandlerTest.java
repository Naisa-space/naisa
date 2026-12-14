package com.naisa.global.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.naisa.domain.user.service.TokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

class OAuth2LoginSuccessHandlerTest {

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void clearsTheOAuthSessionEvenWhenTokenIssuanceFails() {
		TokenService tokenService = mock(TokenService.class);
		AuthCookieService cookieService = mock(AuthCookieService.class);
		OAuth2LoginSuccessHandler handler = new OAuth2LoginSuccessHandler(
			"http://localhost:5173", tokenService, cookieService);
		HttpServletRequest request = mock(HttpServletRequest.class);
		HttpServletResponse response = mock(HttpServletResponse.class);
		HttpSession session = mock(HttpSession.class);
		Authentication authentication = mock(Authentication.class);
		NaisaOAuth2User user = new NaisaOAuth2User(1L, "사용자", Map.of(), List.of());
		when(authentication.getPrincipal()).thenReturn(user);
		when(request.getSession(false)).thenReturn(session);
		when(tokenService.issue(1L)).thenThrow(new IllegalStateException("issuance failed"));
		SecurityContextHolder.getContext().setAuthentication(authentication);

		assertThatThrownBy(() -> handler.onAuthenticationSuccess(request, response, authentication))
			.isInstanceOf(IllegalStateException.class);

		verify(session).invalidate();
		org.assertj.core.api.Assertions.assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
	}
}
