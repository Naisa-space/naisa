package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 견적 비교부터 이사 완료·이력까지의 흐름과 모든 매칭 경로의 접근 권한 */
class MatchFlowTest extends MatchTestSupport {

	private static final List<String> OWNER_ACTIONS = List.of("/cancel-selection", "/cancel-request",
		"/cancel-request/accept", "/cancel-request/reject");
	private static final List<String> PARTNER_ACTIONS = List.of("/accept", "/reject", "/cancel-request",
		"/cancel-request/accept", "/cancel-request/reject", "/start", "/complete");

	@Test
	void fromComparisonToHistory() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		String offers = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers";
		int revision = data(read(owner, offers + "/compare?offerIds=" + offerA + "," + offerB)).get(0).get("revision").asInt();
		long matchId = data(select(owner, projectId, requestId, offerA, revision, PartnerOfferIntegrationTest.key()))
			.get("id").asLong();
		String path = PARTNER_MATCHES + matchId;
		act(partnerA, path + "/accept").andExpect(status().isOk());
		read(owner, offers).andExpect(jsonPath("$.data.stateCounts.matched").value(1))
			.andExpect(jsonPath("$.data.stateCounts.closed").value(1));
		read(partnerA, path + "/contact").andExpect(status().isOk());
		read(partnerA, path + "/layout").andExpect(jsonPath("$.data.pageCount").isNumber());
		act(partnerA, path + "/start").andExpect(status().isOk());
		act(partnerA, path + "/complete").andExpect(status().isOk());
		read(owner, "/api/matches?state=COMPLETED").andExpect(jsonPath("$.data.content[0].id").value(matchId));
		read(partnerA, path).andExpect(jsonPath("$.data.history[*].type",
			contains("SELECT", "ACCEPT", "START", "COMPLETE")));
		select(requestId, offerB).andExpect(jsonPath("$.error.code").value("MATCH_ACTIVE_409"));
	}

	/** 끝난 매칭은 어느 동작으로도 되살아나지 않는다. */
	@Test
	void endedMatchesStayEnded() throws Exception {
		long matchId = confirmed(publishedRequest());
		for (String state : List.of("REJECTED", "CANCELLED", "EXPIRED", "COMPLETED")) {
			jdbcTemplate.update("UPDATE moving_match SET state = ?, confirmed_at = NULL WHERE id = ?", state, matchId);
			for (String action : OWNER_ACTIONS) act(owner, matches(projectId) + matchId + action);
			for (String action : PARTNER_ACTIONS) act(partnerA, PARTNER_MATCHES + matchId + action);
			assertThat(stateOf(matchId)).isEqualTo(state);
		}
		assertThat(count("SELECT COUNT(*) FROM moving_match_event")).isEqualTo(2);
	}

	@Test
	void everyPathChecksTheParty() throws Exception {
		long matchId = confirmed(publishedRequest());
		AppUser stranger = completedUser("외부인");
		Long strangerProject = createProject(stranger);
		String own = matches(projectId) + matchId;
		for (String action : OWNER_ACTIONS) {
			for (AppUser user : List.of(stranger, partnerA, partnerB)) act(user, own + action).andExpect(status().isForbidden());
			act(stranger, matches(strangerProject) + matchId + action).andExpect(status().isNotFound());
			mockMvc.perform(post(own + action).with(csrf())).andExpect(status().isUnauthorized());
		}
		for (String action : PARTNER_ACTIONS) {
			act(partnerB, PARTNER_MATCHES + matchId + action).andExpect(status().isNotFound());
			act(owner, PARTNER_MATCHES + matchId + action).andExpect(status().isForbidden());
			mockMvc.perform(bearer(post(PARTNER_MATCHES + matchId + action), partnerA)).andExpect(status().isForbidden());
		}
		for (String read : List.of("", "/contact", "/layout")) {
			read(partnerB, PARTNER_MATCHES + matchId + read).andExpect(status().isNotFound());
			mockMvc.perform(get(PARTNER_MATCHES + matchId + read)).andExpect(status().isUnauthorized());
		}
		read(stranger, matches(strangerProject) + matchId + "/contact").andExpect(status().isNotFound());
		assertThat(stateOf(matchId)).isEqualTo("CONFIRMED");
	}

	/** 시작과 취소 요청, 수락과 견적 철회가 겹쳐도 앞뒤가 맞는 상태 하나로 끝난다. */
	@RepeatedTest(3)
	void overlappingActionsStayConsistent() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		List<Integer> first = PartnerOfferIntegrationTest.together(2, i -> i == 0
			? act(partnerA, PARTNER_MATCHES + matchId + "/accept") : withdraw(partnerA, offerId));
		assertThat(first).containsExactlyInAnyOrder(200, 409);
		if (first.getFirst() != 200) {
			assertThat(stateOf(matchId)).isEqualTo("EXPIRED");
			return;
		}
		List<Integer> second = PartnerOfferIntegrationTest.together(2, i -> i == 0
			? act(partnerA, PARTNER_MATCHES + matchId + "/start") : act(owner, matches(projectId) + matchId + "/cancel-request"));
		assertThat(second).containsExactlyInAnyOrder(200, 409);
		assertThat(stateOf(matchId)).isEqualTo(second.getFirst() == 200 ? "IN_PROGRESS" : "CANCEL_PENDING");
	}
}
