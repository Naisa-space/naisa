package com.naisa.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import com.naisa.domain.user.service.DemoAccountInitializer;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.security.AuthCookieService;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
	"naisa.demo.enabled=true", "naisa.demo.credentials-file=build/demo-test/credentials.properties",
	"spring.datasource.url=jdbc:h2:mem:demoauth;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles({"test", "demo"})
class DemoLoginIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired DemoAccountInitializer initializer;
	@Autowired AppUserRepository users;
	@Autowired PasswordEncoder encoder;
	@Autowired JdbcTemplate jdbc;

	Properties credentials() throws Exception {
		Properties result = new Properties();
		try (var in = Files.newInputStream(Path.of("build/demo-test/credentials.properties"))) { result.load(in); }
		return result;
	}

	@Test
	void allAccountsUseJwtRefreshAndDatabaseRoles() throws Exception {
		mvc.perform(get("/api/auth/demo")).andExpect(status().isOk());
		for (var account : DemoAccountInitializer.ACCOUNTS.entrySet()) {
			String body = json.writeValueAsString(Map.of("loginId", account.getKey(),
				"password", credentials().getProperty(account.getKey())));
			var response = mvc.perform(post("/api/auth/demo").with(csrf()).contentType("application/json").content(body))
				.andExpect(status().isOk()).andExpect(jsonPath("$.data.expiresIn").value(180)).andReturn().getResponse();
			String token = json.readTree(response.getContentAsString()).at("/data/accessToken").asText();
			String auth = "Bearer " + token;
			mvc.perform(get("/api/users/me").header("Authorization", auth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value(account.getValue().name()))
				.andExpect(jsonPath("$.data.provider").value("DEMO"));
			mvc.perform(get("/api/admin/partners").header("Authorization", auth))
				.andExpect(status().is(account.getValue().name().equals("ADMIN") ? 200 : 403));
			mvc.perform(get("/api/partner/quote-requests").header("Authorization", auth))
				.andExpect(status().is(account.getValue().name().equals("PARTNER") ? 200 : 403));
			var refresh = response.getCookie(AuthCookieService.REFRESH_COOKIE);
			assertThat(refresh.isHttpOnly()).isTrue();
			mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh)).andExpect(status().isOk());
			mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh)).andExpect(status().isUnauthorized());
		}
	}

	@Test
	void rejectsWrongPasswordUnknownAccountAndMissingCsrf() throws Exception {
		String wrong = UUID.randomUUID().toString();
		for (String id : List.of("demo-user", "unknown")) {
			String body = json.writeValueAsString(Map.of("loginId", id, "password", wrong));
			mvc.perform(post("/api/auth/demo").with(csrf()).contentType("application/json").content(body))
				.andExpect(status().isUnauthorized());
			mvc.perform(post("/api/auth/demo").contentType("application/json").content(body))
				.andExpect(status().isUnauthorized());
		}
	}

	@Test
	void initializationPreservesPasswordsUsersAndPartnerCoverage() throws Exception {
		var before = Files.readAllBytes(Path.of("build/demo-test/credentials.properties"));
		var hashes = new HashMap<String, String>();
		for (String id : DemoAccountInitializer.ACCOUNTS.keySet()) hashes.put(id, users.findByDemoLoginId(id).orElseThrow().getPasswordHash());
		initializer.run(null);
		assertThat(users.count()).isEqualTo(4);
		assertThat(Files.readAllBytes(Path.of("build/demo-test/credentials.properties"))).isEqualTo(before);
		assertThat(new HashSet<>(credentials().values())).hasSize(4);
		for (String id : hashes.keySet()) {
			assertThat(users.findByDemoLoginId(id).orElseThrow().getPasswordHash()).isEqualTo(hashes.get(id));
			assertThat(encoder.matches(credentials().getProperty(id), hashes.get(id))).isTrue();
		}
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM moving_company WHERE approval_status='APPROVED'", Integer.class)).isEqualTo(2);
		assertThat(jdbc.queryForList("SELECT region_code FROM moving_company_region", String.class))
			.containsExactlyInAnyOrder("SEOUL", "GYEONGGI", "SEOUL", "GYEONGGI");
		assertThat(jdbc.queryForList("SELECT service_code FROM moving_company_service", String.class)).containsExactly("HOME", "HOME");
	}
}
