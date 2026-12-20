package com.naisa.domain.quote.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 12~21단계 조회 API를 한 번에 훑어 회원·업체·관리자의 경계를 확인한다. 단계마다의 세부 권한은 각 단계 테스트가 본다. */
class ServiceRoleAccessTest extends AdminOperationTestSupport {

	@Test
	void eachRoleReachesOnlyItsOwnApis() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		long offerId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM quote_offer", Long.class);
		String project = "/api/projects/" + projectId;
		String request = project + "/quote-requests/" + requestId;
		expectOnly(owner, "PROJECT_403", List.of(project + "/moving-items", project + "/quote-requests", request,
			request + "/inventory", request + "/layout", request + "/targets", request + "/offers",
			request + "/offers/" + offerId, project + "/matches", matches(projectId) + matchId,
			matches(projectId) + matchId + "/contact", reviewPath(projectId, matchId)));
		expectOnly(partnerA, "AUTH_PARTNER_403", List.of("/api/partner/me", REQUESTS, REQUESTS + "/" + requestId,
			REQUESTS + "/" + requestId + "/inventory", REQUESTS + "/" + requestId + "/layout", OFFERS,
			OFFERS + "/" + offerId, OFFERS + "/" + offerId + "/revisions", "/api/partner/matches",
			PARTNER_MATCHES + matchId, PARTNER_MATCHES + matchId + "/contact", PARTNER_MATCHES + matchId + "/layout",
			"/api/partner/reviews"));
		expectOnly(admin, "AUTH_ADMIN_403", List.of("/api/admin/dashboard", "/api/admin/partner-applications",
			"/api/admin/partner-applications/" + companyId(partnerA), "/api/admin/partners", "/api/admin/audit-logs",
			"/api/admin/quote-requests", "/api/admin/quote-requests/" + requestId, "/api/admin/quote-offers",
			"/api/admin/matches", "/api/admin/matches/" + matchId, REPORTS, "/api/admin/operation-stats"));
	}

	/** 주인만 200이고, 다른 두 역할은 403, 비로그인은 401이다. */
	private void expectOnly(AppUser allowed, String code, List<String> paths) throws Exception {
		for (String path : paths) {
			read(allowed, path).andExpect(status().isOk());
			for (AppUser other : List.of(owner, partnerA, admin)) {
				if (other == allowed) continue;
				read(other, path).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value(code));
			}
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
		}
	}
}
