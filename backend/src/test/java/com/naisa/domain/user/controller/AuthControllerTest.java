package com.naisa.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.naisa.domain.user.service.TokenService;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.security.JwtTokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

	@Mock TokenService tokenService;
	@Mock JwtTokenService jwtTokenService;
	@Mock AuthCookieService cookieService;
	@Mock HttpServletRequest request;
	@Mock HttpServletResponse response;
	@InjectMocks AuthController controller;

	@Test
	void exchangeReturnsTheAccessTokensRemainingLifetime() {
		JwtTokenService.VerifiedToken verified = new JwtTokenService.VerifiedToken(1L,
			Instant.parse("2026-12-11T00:01:00Z"));
		when(cookieService.read(request, AuthCookieService.ACCESS_HANDOFF_COOKIE)).thenReturn("handoff");
		when(jwtTokenService.verifyAccessToken("handoff")).thenReturn(verified);
		when(jwtTokenService.remainingSeconds(verified)).thenReturn(42L);

		AuthController.TokenResponse data = controller.exchange(request, response).data();

		assertThat(data.expiresIn()).isEqualTo(42);
		verify(cookieService).clearAccessHandoff(response);
	}
}
