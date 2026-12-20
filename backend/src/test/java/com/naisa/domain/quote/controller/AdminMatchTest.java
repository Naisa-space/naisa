package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** 관리자 이사 매칭 현황 */
class AdminMatchTest extends AdminOperationTestSupport {

	static final String ADMIN_MATCHES = "/api/admin/matches";

	@Test
	void filtersByStateCompanyAndKeyword() throws Exception {
		long pending = selected(publishedRequest(), submittedByB());
		Completed done = completedWith(partnerA);
		expectTotal(ADMIN_MATCHES, 2);
		expectTotal(ADMIN_MATCHES + "?state=PENDING", 1);
		expectTotal(ADMIN_MATCHES + "?state=PENDING&state=COMPLETED", 2);
		expectTotal(ADMIN_MATCHES + "?state=CANCELLED", 0);
		expectTotal(ADMIN_MATCHES + "?q=" + pending, 1);
		read(admin, ADMIN_MATCHES + "?companyId=" + companyId(partnerA)).andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(done.matchId()))
			.andExpect(jsonPath("$.data.content[0].state").value("COMPLETED"))
			.andExpect(jsonPath("$.data.content[0].companyName").value("가이사"))
			.andExpect(jsonPath("$.data.content[0].totalWon").value(1_000_000));
		read(admin, ADMIN_MATCHES + "?state=UNKNOWN").andExpect(status().isBadRequest());
	}

	/** 확정 뒤 취소된 매칭은 확정과 취소 양쪽에 들어가고, 거절은 취소로 세지 않는다. */
	@Test
	void basisPicksMatchesByEvent() throws Exception {
		long cancelled = confirmed(publishedRequest());
		act(owner, matches(projectId) + cancelled + "/cancel-request").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + cancelled + "/cancel-request/accept").andExpect(status().isOk());
		Long other = createProject(owner);
		long request = publishedRequest(other, "SEOUL", HOME, 10);
		long rejected = data(select(owner, other, request, submitted(partnerA, request, 800_000), 1,
			PartnerOfferIntegrationTest.key())).get("id").asLong();
		act(partnerA, PARTNER_MATCHES + rejected + "/reject").andExpect(status().isOk());

		expectTotal(ADMIN_MATCHES + "?basis=SELECTED", 2);
		expectTotal(ADMIN_MATCHES + "?basis=CONFIRMED", 1);
		expectTotal(ADMIN_MATCHES + "?basis=CANCELLED", 1);
		expectTotal(ADMIN_MATCHES + "?basis=COMPLETED", 0);
		setTime("moving_match", "closed_at", cancelled, "2026-03-31T15:00:00");
		expectTotal(ADMIN_MATCHES + "?basis=CANCELLED&from=2026-03-01&to=2026-03-31", 0);
		expectTotal(ADMIN_MATCHES + "?basis=CANCELLED&from=2026-04-01&to=2026-04-01", 1);
	}

	@Test
	void detailShowsHistoryWithoutPersonalInformation() throws Exception {
		long matchId = confirmed(publishedRequest());
		read(admin, ADMIN_MATCHES + "/" + matchId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.match.state").value("CONFIRMED"))
			.andExpect(jsonPath("$.data.history.length()").value(2))
			.andExpect(jsonPath("$.data.history[1].type").value("ACCEPT"));
		for (String path : new String[] { ADMIN_MATCHES, ADMIN_MATCHES + "/" + matchId }) {
			assertThat(read(admin, path).andReturn().getResponse().getContentAsString())
				.doesNotContain("비밀", "이사고객", "01099998888", "06236", "피아노", "010-1234-5678");
		}
		read(admin, ADMIN_MATCHES + "/999999").andExpect(status().isNotFound());
	}

	private long submittedByB() throws Exception {
		long requestId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM quote_request", Long.class);
		return submitted(partnerB, requestId, 700_000);
	}
}
