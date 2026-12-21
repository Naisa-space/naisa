package com.naisa.domain.user.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockCookie;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;
import com.naisa.domain.user.repository.RefreshTokenRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.exception.BusinessException;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtAuthenticationIntegrationTest {

	@Autowired MockMvc mockMvc;
	@Autowired AppUserRepository users;
	@Autowired OAuthIdentityRepository identities;
	@Autowired RefreshTokenRepository refreshTokens;
	@Autowired TokenService tokenService;
	private AppUser user;

	@BeforeEach
	void setUp() {
		refreshTokens.deleteAll();
		identities.deleteAll();
		users.deleteAll();
		user = users.save(new AppUser("JWT 사용자", "jwt@example.com"));
	}

	@AfterEach
	void tearDown() {
		refreshTokens.deleteAll();
		identities.deleteAll();
		users.deleteAll();
	}

	@Test
 void demoEndpointsAreAbsentByDefault() throws Exception {
  mockMvc.perform(get("/api/auth/demo")).andExpect(status().isNotFound());
  mockMvc.perform(post("/api/auth/demo").with(csrf()).contentType(MediaType.APPLICATION_JSON)
   .content("{}")).andExpect(status().isNotFound());
 }

	@Test
	void authenticatesBearerAccessTokenAndRejectsRefreshToken() throws Exception {
		TokenService.TokenPair pair = tokenService.issue(user.getId());
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + pair.accessToken()))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(user.getId()));
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + pair.refreshToken()))
			.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error.code").value("COMMON_401"));
	}

	@Test
	void returnsForbiddenForMissingCsrfAfterBearerAuthentication() throws Exception {
		TokenService.TokenPair pair = tokenService.issue(user.getId());

		mockMvc.perform(post("/api/users/me/signup")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + pair.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"secured\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMMON_403"));
	}

	@Test
	void rotatesRefreshAndRejectsPreviousTokenAfterRefreshAndLogout() throws Exception {
		TokenService.TokenPair first = tokenService.issue(user.getId());
		MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh").with(csrf())
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, first.refreshToken())))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.expiresIn").value(180)).andReturn();
		String rotated = refreshed.getResponse().getCookie(AuthCookieService.REFRESH_COOKIE).getValue();

		mockMvc.perform(post("/api/auth/refresh").with(csrf())
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, first.refreshToken())))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/auth/logout").with(csrf())
				.header(HttpHeaders.AUTHORIZATION, "Bearer expired-or-invalid")
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, rotated)))
			.andExpect(status().isOk());
		mockMvc.perform(post("/api/auth/refresh").with(csrf())
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, rotated)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void logoutWithRotatedTokenAncestorRevokesTheWholeLoginSession() throws Exception {
		TokenService.TokenPair first = tokenService.issue(user.getId());
		TokenService.TokenPair rotated = tokenService.rotate(first.refreshToken());

		tokenService.revoke(first.refreshToken());

		mockMvc.perform(post("/api/auth/refresh").with(csrf())
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, rotated.refreshToken())))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void concurrentRefreshAndLogoutCannotLeaveADescendantRefreshTokenActive() throws Exception {
		TokenService.TokenPair first = tokenService.issue(user.getId());
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService workers = Executors.newFixedThreadPool(2);
		try {
			Future<TokenService.TokenPair> refresh = workers.submit(() -> {
				start.await();
				try {
					return tokenService.rotate(first.refreshToken());
				}
				catch (BusinessException rejected) {
					return null;
				}
			});
			Future<?> logout = workers.submit(() -> {
				start.await();
				tokenService.revoke(first.refreshToken());
				return null;
			});
			start.countDown();
			TokenService.TokenPair descendant = refresh.get(10, TimeUnit.SECONDS);
			logout.get(10, TimeUnit.SECONDS);

			if (descendant != null) {
				org.assertj.core.api.Assertions.assertThatThrownBy(
					() -> tokenService.rotate(descendant.refreshToken()))
					.isInstanceOf(BusinessException.class);
			}
		}
		finally {
			workers.shutdownNow();
		}
	}
}
