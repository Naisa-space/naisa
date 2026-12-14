package com.naisa.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockHttpSession;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;
import com.naisa.domain.user.repository.RefreshTokenRepository;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserAuthenticationIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private OAuthIdentityRepository oAuthIdentityRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private ClientRegistrationRepository clientRegistrationRepository;

	private AppUser user;

	@BeforeEach
	void setUp() {
		refreshTokenRepository.deleteAll();
		oAuthIdentityRepository.deleteAll();
		appUserRepository.deleteAll();
		user = appUserRepository.save(new AppUser("나이사 사용자", null));
	}

	@Test
	void rejectsProtectedApiWithoutAuthentication() throws Exception {
		mockMvc.perform(get("/api/users/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("COMMON_401"));
	}

	@Test
	void requestsOnlyConfiguredKakaoConsentItems() {
		assertThat(clientRegistrationRepository.findByRegistrationId("kakao").getScopes())
			.containsExactlyInAnyOrder("profile_nickname", "account_email");
	}

	@Test
	void rejectsUnauthenticatedProfileUpdateAsUnauthorized() throws Exception {
		mockMvc.perform(put("/api/users/me")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"새 이름\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("COMMON_401"));
	}

	@Test
	void getsAndUpdatesOwnProfile() throws Exception {
		NaisaOAuth2User principal = principal();

		mockMvc.perform(get("/api/users/me").with(oauth2Login().oauth2User(principal)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(user.getId()))
			.andExpect(jsonPath("$.data.displayName").value("나이사 사용자"))
			.andExpect(jsonPath("$.data.provider").value("KAKAO"));

		mockMvc.perform(post("/api/users/me/signup")
				.with(oauth2Login().oauth2User(principal))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"나이사 사용자\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.signupCompleted").value(true));

		mockMvc.perform(put("/api/users/me")
				.with(oauth2Login().oauth2User(principal))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"새 이름\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.displayName").value("새 이름"));

		mockMvc.perform(get("/api/users/me").with(oauth2Login().oauth2User(principal)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.displayName").value("새 이름"));
	}

	@Test
	void incompleteUserCannotUseGeneralApiAndCanFinishAfterRelogin() throws Exception {
		mockMvc.perform(put("/api/users/me").with(oauth2Login().oauth2User(principal()))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"새 이름\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("USER_403"));
		mockMvc.perform(get("/api/users/me").with(oauth2Login().oauth2User(principal())))
			.andExpect(jsonPath("$.data.signupCompleted").value(false));
		mockMvc.perform(post("/api/users/me/signup").with(oauth2Login().oauth2User(principal()))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\" \"}"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/users/me/signup").with(oauth2Login().oauth2User(principal()))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"새 이름\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(post("/api/users/me/signup").with(oauth2Login().oauth2User(principal()))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"다시 가입\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("USER_409"));
	}

	@Test
	void principalCannotCompleteAnotherUsersSignup() throws Exception {
		AppUser other = appUserRepository.save(new AppUser("다른 사용자", "other@example.com"));
		mockMvc.perform(post("/api/users/me/signup").with(oauth2Login().oauth2User(principal()))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"내 이름\"}"))
			.andExpect(status().isOk());
		assertThat(appUserRepository.findById(other.getId()).orElseThrow().isSignupCompleted()).isFalse();
	}

	@Test
	void rejectsProfileUpdateWithoutCsrfToken() throws Exception {
		mockMvc.perform(put("/api/users/me")
				.with(oauth2Login().oauth2User(principal()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"새 이름\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMMON_403"));
		assertThat(appUserRepository.findById(user.getId()).orElseThrow().getDisplayName())
			.isEqualTo("나이사 사용자");
	}

	@Test
	void invalidatesSessionOnLogout() throws Exception {
		MvcResult authenticated = mockMvc.perform(get("/api/users/me").with(oauth2Login().oauth2User(principal())))
			.andExpect(status().isOk())
			.andReturn();
		MockHttpSession session = (MockHttpSession)authenticated.getRequest().getSession(false);

		mockMvc.perform(post("/api/auth/logout").session(session).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true));

		assertThat(session.isInvalid()).isTrue();
		mockMvc.perform(get("/api/users/me"))
			.andExpect(status().isUnauthorized());
	}

	private NaisaOAuth2User principal() {
		return new NaisaOAuth2User(
			user.getId(),
			user.getDisplayName(),
			Map.of("id", "kakao-test"),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}
}
