package com.naisa.domain.visit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.naisa.domain.visit.service.DailyVisitStat;
import com.naisa.domain.visit.service.VisitService;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:visitstats;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VisitStatsIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;
	@Autowired VisitService visitService;

	@BeforeEach
	void clean() {
		jdbc.update("DELETE FROM site_visit");
		jdbc.update("DELETE FROM site_visitor");
		jdbc.update("DELETE FROM daily_visit_stat");
	}

	private String visit(String visitorId) throws Exception {
		return json.writeValueAsString(Map.of("visitorId", visitorId));
	}

	private String signup(String loginId) throws Exception {
		String body = json.writeValueAsString(Map.of("loginId", loginId, "password", "abc12345!"));
		String response = mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return json.readTree(response).at("/data/accessToken").asString();
	}

	@Test
	void countsEachVisitorOncePerDayAndStoresOnlyHashes() throws Exception {
		String browser = UUID.randomUUID().toString();
		mvc.perform(post("/api/visits").with(csrf()).contentType("application/json").content(visit(browser)))
			.andExpect(status().isNoContent());
		mvc.perform(post("/api/visits").with(csrf()).contentType("application/json").content(visit(browser)))
			.andExpect(status().isNoContent());
		mvc.perform(post("/api/visits").with(csrf()).contentType("application/json")
			.content(visit(UUID.randomUUID().toString()))).andExpect(status().isNoContent());
		String token = signup("visitor01");
		mvc.perform(post("/api/visits").with(csrf()).header("Authorization", "Bearer " + token)
			.contentType("application/json").content(visit(browser))).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM site_visit", Integer.class)).isEqualTo(3);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM site_visit WHERE member = TRUE", Integer.class)).isEqualTo(1);
		assertThat(jdbc.queryForList("SELECT visitor_hash FROM site_visitor", String.class))
			.allSatisfy(hash -> assertThat(hash).hasSize(64).doesNotContain(browser).doesNotContain("user"));
	}

	@Test
	void rejectsBadVisitorIdAndMissingCsrf() throws Exception {
		mvc.perform(post("/api/visits").with(csrf()).contentType("application/json").content(visit("not-a-uuid")))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/visits").contentType("application/json").content(visit(UUID.randomUUID().toString())))
			.andExpect(status().is4xxClientError());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM site_visit", Integer.class)).isZero();
	}

	@Test
	void aggregatesADayIntoOneRowAndKeepsCumulativeCounts() {
		LocalDate day = LocalDate.of(2026, 12, 20);
		LocalDateTime at = LocalDateTime.of(2026, 12, 20, 3, 0);
		jdbc.update("INSERT INTO site_visitor VALUES (?, ?, ?)", "a".repeat(64), day.minusDays(3), at);
		jdbc.update("INSERT INTO site_visitor VALUES (?, ?, ?)", "b".repeat(64), day, at);
		jdbc.update("INSERT INTO site_visitor VALUES (?, ?, ?)", "c".repeat(64), day.plusDays(1), at);
		jdbc.update("INSERT INTO site_visit VALUES (?, ?, ?, ?)", day, "a".repeat(64), true, at);
		jdbc.update("INSERT INTO site_visit VALUES (?, ?, ?, ?)", day, "b".repeat(64), false, at);
		jdbc.update("INSERT INTO site_visit VALUES (?, ?, ?, ?)", day.plusDays(1), "c".repeat(64), false, at);

		DailyVisitStat stat = visitService.aggregate(day);
		visitService.aggregate(day);

		assertThat(stat.visitorCount()).isEqualTo(2);
		assertThat(stat.memberVisitorCount()).isEqualTo(1);
		assertThat(stat.newVisitorCount()).isEqualTo(1);
		assertThat(stat.cumulativeVisitorCount()).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM daily_visit_stat WHERE stat_date = ?", Integer.class, day))
			.isEqualTo(1);
	}

	@Test
	void adminReadsStoredDaysAndTodaysLiveCount() throws Exception {
		visitService.aggregate(LocalDate.now(VisitService.KST).minusDays(1));
		String token = signup("visitor02");

		mvc.perform(get("/api/admin/visit-stats").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden());
		jdbc.update("UPDATE app_user SET role = 'ADMIN' WHERE login_id = 'visitor02'");
		mvc.perform(get("/api/admin/visit-stats").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.days.length()").value(1))
			.andExpect(jsonPath("$.data.today.date").value(LocalDate.now(VisitService.KST).toString()))
			.andExpect(jsonPath("$.data.today.newVisitorCount").value(greaterThanOrEqualTo(0)))
			.andExpect(jsonPath("$.data.today.signupCount").value(greaterThanOrEqualTo(1)))
			.andExpect(jsonPath("$.data.today.cumulativeUserCount").value(greaterThanOrEqualTo(1)));
		mvc.perform(get("/api/admin/visit-stats").param("from", "2026-12-10").param("to", "2026-12-01")
			.header("Authorization", "Bearer " + token)).andExpect(status().isBadRequest());
	}
}
