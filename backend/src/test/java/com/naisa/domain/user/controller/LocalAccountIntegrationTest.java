package com.naisa.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.naisa.global.security.AuthCookieService;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:localaccount;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LocalAccountIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;

	private String body(String loginId, String password) throws Exception {
		return json.writeValueAsString(Map.of("loginId", loginId, "password", password));
	}

	@Test
	void signupLogsInAndThenLogsInAgainWithSamePassword() throws Exception {
		var signup = mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json")
				.content(body("naisa01", "abc12345!")))
			.andExpect(status().isCreated()).andExpect(jsonPath("$.data.expiresIn").value(180))
			.andReturn().getResponse();
		assertThat(signup.getCookie(AuthCookieService.REFRESH_COOKIE).isHttpOnly()).isTrue();
		String token = json.readTree(signup.getContentAsString()).at("/data/accessToken").asText();

		mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.displayName").value("naisa01"))
			.andExpect(jsonPath("$.data.signupCompleted").value(true))
			.andExpect(jsonPath("$.data.provider").value("LOCAL"))
			.andExpect(jsonPath("$.data.mibtOnboardingStatus").value("PENDING"));
		String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE login_id = 'naisa01'", String.class);
		assertThat(hash).startsWith("$2").doesNotContain("abc12345!");

		mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content(body("naisa01", "abc12345!")))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.accessToken").isNotEmpty());
	}

	@Test
	void rejectsDuplicateIdInvalidInputWrongPasswordAndMissingCsrf() throws Exception {
		mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body("taken01", "abc12345!")))
			.andExpect(status().isCreated());
		mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body("taken01", "xyz98765?")))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("USER_LOGIN_ID_409"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE display_name = 'taken01'", Integer.class)).isEqualTo(1);

		mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body("Bad-Id", "abc12345!")))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body("goodid", "short1!")))
			.andExpect(status().isBadRequest());

		mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content(body("taken01", "wrong123!")))
			.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content(body("nobody", "abc12345!")))
			.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/signup").contentType("application/json").content(body("nocsrf1", "abc12345!")))
			.andExpect(status().is4xxClientError());
	}
}
