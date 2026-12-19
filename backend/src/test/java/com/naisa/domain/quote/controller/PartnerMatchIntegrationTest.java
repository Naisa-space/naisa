package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** 업체가 받은 매칭 */
class PartnerMatchIntegrationTest extends MatchTestSupport {

	@Test
	void companyReadsOnlyItsMatchesWithoutPersonalInfo() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerA);

		String list = read(partnerA, "/api/partner/matches?state=PENDING&state=CONFIRMED").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(matchId))
			.andExpect(jsonPath("$.data.content[0].fromRegion").value("SEOUL"))
			.andExpect(jsonPath("$.data.content[0].totalWon").value(1_000_000))
			.andReturn().getResponse().getContentAsString();
		String detail = read(partnerA, PARTNER_MATCHES + matchId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.actions[0]").value("ACCEPT"))
			.andExpect(jsonPath("$.data.actions[1]").value("REJECT"))
			.andExpect(jsonPath("$.data.projectId").isEmpty())
			.andExpect(jsonPath("$.data.move.memo").value("피아노 있음"))
			.andReturn().getResponse().getContentAsString();
		assertThat(list + detail).doesNotContain("비밀", "1201호", "06236", "소유자", "@example.com");

		read(partnerA, "/api/partner/matches?state=CONFIRMED").andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, "/api/partner/matches").andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, PARTNER_MATCHES + matchId).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MATCH_404"));
		read(owner, "/api/partner/matches").andExpect(status().isForbidden());
		read(partnerA, "/api/partner/matches?state=UNKNOWN").andExpect(status().isBadRequest());
		setCompany(partnerA, "service_status", "SUSPENDED");
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
	}
}
