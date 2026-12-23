package com.naisa.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.service.AccountWithdrawalService;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.security.AuthCookieService;
import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:withdrawal;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountWithdrawalIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;
	@Autowired UserService users;
	@Autowired ProjectService projects;
	@Autowired TokenService tokens;
	@Autowired AccountWithdrawalService withdrawals;

	record Account(Long id, String login, String access, String refresh) { }

	private Account account() throws Exception {
		String login = "w" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		var response = mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json")
			.content(json.writeValueAsString(Map.of("loginId", login, "password", "abc12345!"))))
			.andExpect(status().isCreated()).andReturn().getResponse();
		String access = json.readTree(response.getContentAsString()).at("/data/accessToken").asString();
		Long id = jdbc.queryForObject("SELECT id FROM app_user WHERE login_id = ?", Long.class, login);
		users.updateProfile(id, "나이사");
		return new Account(id, login, access, response.getCookie(AuthCookieService.REFRESH_COOKIE).getValue());
	}

	private MockHttpServletRequestBuilder withdraw(Account account, String phrase) throws Exception {
		return post("/api/users/me/withdrawal").with(csrf()).header("Authorization", "Bearer " + account.access())
			.contentType("application/json").content(json.writeValueAsString(Map.of("confirmation", phrase)));
	}

	@Test
	void validatesExactCurrentNicknameAndOnlyTheAuthenticatedAccount() throws Exception {
		Account self = account(), other = account();
		for (String wrong : List.of("나이사 탈퇴하겠습니다", "나이사  탈퇴하겠습니다.", " 나이사 탈퇴하겠습니다.", "나이사 탈퇴하겠습니다. ", "타인 탈퇴하겠습니다.")) {
			mvc.perform(withdraw(self, wrong)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("USER_WITHDRAWAL_400"));
		}
		users.updateProfile(self.id(), "새 닉네임");
		mvc.perform(withdraw(self, "나이사 탈퇴하겠습니다.")).andExpect(status().isBadRequest());
		var request = withdraw(self, "새 닉네임 탈퇴하겠습니다.")
			.content(json.writeValueAsString(Map.of("confirmation", "새 닉네임 탈퇴하겠습니다.", "userId", other.id())));
		mvc.perform(request).andExpect(status().isNoContent());
		assertThat(users.findAccess(self.id())).isEmpty();
		assertThat(users.findAccess(other.id())).isPresent();
	}

	@Test
	void clearsAllSessionsCookiesAndRejectsPreviouslyIssuedTokens() throws Exception {
		Account account = account();
		var secondDevice = tokens.issue(account.id());
		var response = mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다."))
			.andExpect(status().isNoContent()).andReturn().getResponse();
		for (String name : List.of(AuthCookieService.REFRESH_COOKIE, AuthCookieService.ACCESS_HANDOFF_COOKIE, "JSESSIONID")) {
			assertThat(response.getCookie(name).getMaxAge()).isZero();
		}
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auth_refresh_token WHERE user_id = ? AND revoked_at IS NULL", Integer.class, account.id())).isZero();
		for (String token : List.of(account.access(), secondDevice.accessToken())) {
			for (String path : List.of("/api/users/me", "/api/projects")) {
				mvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
			}
		}
		for (String refresh : List.of(account.refresh(), secondDevice.refreshToken())) {
			mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(new Cookie(AuthCookieService.REFRESH_COOKIE, refresh)))
				.andExpect(status().isUnauthorized());
		}
		mvc.perform(post("/api/auth/exchange").with(csrf()).cookie(new Cookie(AuthCookieService.ACCESS_HANDOFF_COOKIE, account.access())))
			.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
			.content(json.writeValueAsString(Map.of("loginId", account.login(), "password", "abc12345!"))))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void requiresAuthenticationAndCsrf() throws Exception {
		Account account = account();
		mvc.perform(post("/api/users/me/withdrawal").with(csrf()).contentType("application/json")
			.content("{\"confirmation\":\"나이사 탈퇴하겠습니다.\"}" )).andExpect(status().is4xxClientError());
		mvc.perform(post("/api/users/me/withdrawal").header("Authorization", "Bearer " + account.access())
			.contentType("application/json").content("{\"confirmation\":\"나이사 탈퇴하겠습니다.\"}"))
			.andExpect(status().is4xxClientError());
		assertThat(users.findAccess(account.id())).isPresent();
	}

	@Test
	void retainsWorkspaceAndInquiryAndBlocksUntilOpenQuotesAreCancelled() throws Exception {
		Account account = account();
		Long project = projects.createProject(account.id(), "보존할 작업", null, UUID.randomUUID().toString()).id();
		jdbc.update("INSERT INTO inquiry(user_id, category, title, content, client_hash, created_at, workspace_id) VALUES (?, 'QUESTION', '이력', '보존', ?, CURRENT_TIMESTAMP, ?)", account.id(), "0".repeat(64), project);
		jdbc.update("INSERT INTO quote_request(project_id, created_by, create_key, status, created_at, updated_at) VALUES (?, ?, ?, 'OPEN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", project, account.id(), UUID.randomUUID().toString());
		mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다.")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("USER_WITHDRAWAL_409"));
		assertThat(users.findAccess(account.id())).isPresent();
		jdbc.update("UPDATE quote_request SET status = 'CANCELLED' WHERE project_id = ?", project);
		mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다.")).andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM move_project WHERE id = ? AND deleted_at IS NULL", Integer.class, project)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry WHERE user_id = ?", Integer.class, account.id())).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM quote_request WHERE project_id = ?", Integer.class, project)).isEqualTo(1);
	}

	@Test
	void refreshRacingWithWithdrawalCannotLeaveAnActiveToken() throws Exception {
		Account account = account();
		CountDownLatch start = new CountDownLatch(1);
		var refresh = CompletableFuture.runAsync(() -> {
			await(start);
			try { tokens.rotate(account.refresh()); }
			catch (BusinessException failure) { assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED); }
		});
		var withdrawal = CompletableFuture.runAsync(() -> { await(start); withdrawals.withdraw(account.id(), "나이사 탈퇴하겠습니다."); });
		start.countDown();
		CompletableFuture.allOf(refresh, withdrawal).get(15, TimeUnit.SECONDS);
		assertThat(users.findAccess(account.id())).isEmpty();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auth_refresh_token WHERE user_id = ? AND revoked_at IS NULL", Integer.class, account.id())).isZero();
		assertThatThrownBy(() -> tokens.issue(account.id())).isInstanceOf(BusinessException.class);
	}

	@Test
	void requesterAndCompanyCannotLeaveUnfinishedOffersOrMatches() throws Exception {
		Account owner = account(), manager = account();
		Long project = projects.createProject(owner.id(), "거래 상태 확인", null, UUID.randomUUID().toString()).id();
		jdbc.update("INSERT INTO moving_company(manager_id, name, created_at, updated_at) VALUES (?, '테스트 업체', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", manager.id());
		Long company = jdbc.queryForObject("SELECT id FROM moving_company WHERE manager_id = ?", Long.class, manager.id());
		jdbc.update("INSERT INTO quote_request(project_id, created_by, create_key, status, created_at, updated_at) VALUES (?, ?, ?, 'CLOSED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", project, owner.id(), UUID.randomUUID().toString());
		Long request = jdbc.queryForObject("SELECT id FROM quote_request WHERE project_id = ?", Long.class, project);
		jdbc.update("INSERT INTO quote_offer(request_id, company_id, submit_key, base_won, total_won, vehicle_size, vehicle_count, crew_count, valid_until, submitted_by, submitted_at, updated_at) VALUES (?, ?, ?, 10000, 10000, '1TON', 1, 1, DATEADD('DAY', 7, CURRENT_TIMESTAMP), ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", request, company, UUID.randomUUID().toString(), manager.id());
		Long offer = jdbc.queryForObject("SELECT id FROM quote_offer WHERE request_id = ?", Long.class, request);
		for (Account account : List.of(owner, manager)) {
			mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다.")).andExpect(status().isConflict());
		}
		jdbc.update("UPDATE quote_offer SET status = 'MATCHED' WHERE id = ?", offer);
		jdbc.update("INSERT INTO moving_match(project_id, request_id, offer_id, offer_revision, offer_total_won, offer_valid_until, offer_content, select_key, selected_by, selected_at, updated_at) VALUES (?, ?, ?, 1, 10000, DATEADD('DAY', 7, CURRENT_TIMESTAMP), '{}', ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", project, request, offer, UUID.randomUUID().toString(), owner.id());
		for (String state : List.of("PENDING", "CONFIRMED", "CANCEL_PENDING", "IN_PROGRESS")) {
			jdbc.update("UPDATE moving_match SET state = ? WHERE project_id = ?", state, project);
			for (Account account : List.of(owner, manager)) {
				mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다.")).andExpect(status().isConflict());
			}
		}
		jdbc.update("UPDATE moving_match SET state = 'COMPLETED' WHERE project_id = ?", project);
		for (Account account : List.of(owner, manager)) {
			mvc.perform(withdraw(account, "나이사 탈퇴하겠습니다.")).andExpect(status().isNoContent());
		}
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM moving_match WHERE project_id = ?", Integer.class, project)).isEqualTo(1);
	}

	private void await(CountDownLatch start) {
		try { if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("timeout"); }
		catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IllegalStateException(exception); }
	}
}
