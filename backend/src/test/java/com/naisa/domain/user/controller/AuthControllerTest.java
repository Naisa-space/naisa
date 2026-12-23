package com.naisa.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.user.service.UserService;
import com.naisa.domain.user.domain.UserAccess;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.security.JwtTokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

	@Mock TokenService tokenService;
	@Mock JwtTokenService jwtTokenService;
	@Mock AuthCookieService cookieService;
	@Mock UserService userService;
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
		when(userService.findAccess(1L)).thenReturn(Optional.of(new UserAccess(true, UserRole.USER)));

		AuthController.TokenResponse data = controller.exchange(request, response).data();

		assertThat(data.expiresIn()).isEqualTo(42);
		verify(cookieService).clearAccessHandoff(response);
	}
}
