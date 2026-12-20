package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 현장 배치 가이드(매칭의 배치도)는 확정부터 완료까지 그 업체에만 열린다. */
class SiteLayoutAccessTest extends MatchTestSupport {

	@Test
	void onlyTheConfirmedCompanyReadsTheSiteLayout() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		String layout = PARTNER_MATCHES + matchId + "/layout";
		AppUser neverQuoted = partner("다이사", List.of("SEOUL"), List.of());

		read(partnerA, layout).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("MATCH_CONTACT_403"));
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		for (String action : List.of("", "/start", "/complete")) {
			if (!action.isEmpty()) act(partnerA, PARTNER_MATCHES + matchId + action).andExpect(status().isOk());
			read(partnerA, layout).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.pages[0].furniture.length()").value(2));
			for (AppUser other : List.of(partnerB, neverQuoted)) {
				read(other, layout).andExpect(status().isNotFound());
				read(other, REQUESTS + "/" + requestId + "/layout").andExpect(status().isNotFound());
			}
			read(owner, layout).andExpect(status().isForbidden());
		}
		assertThat(stateOf(matchId)).isEqualTo("COMPLETED");
	}
}
