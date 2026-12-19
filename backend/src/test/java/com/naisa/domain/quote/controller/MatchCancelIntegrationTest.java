package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** 확정 뒤의 취소는 양측이 동의해야 한다 */
class MatchCancelIntegrationTest extends MatchTestSupport {

	@Test
	void companyAcceptsRequesterCancel() throws Exception {
		long requestId = publishedRequest();
		long offerB = submitted(partnerB, requestId, 700_000);
		long matchId = confirmed(requestId);
		String own = matches(projectId) + matchId;
		mockMvc.perform(json(post(own + "/cancel-request"), owner, "{\"reason\":\" \"}")).andExpect(status().isBadRequest());
		for (int i = 0; i < 2; i++) {
			act(owner, own + "/cancel-request").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("CANCEL_PENDING"))
				.andExpect(jsonPath("$.data.cancelRequest.status").value("PENDING"))
				.andExpect(jsonPath("$.data.cancelRequest.requestedBy").value("REQUESTER"));
		}
		// 요청한 쪽은 스스로 확정할 수 없다.
		act(owner, own + "/cancel-request/accept").andExpect(status().isConflict());
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(jsonPath("$.data.actions[0]").value("ACCEPT_CANCEL"))
			.andExpect(jsonPath("$.data.cancelRequest.reason").value("일정이 바뀌었습니다"));
		act(partnerB, PARTNER_MATCHES + matchId + "/cancel-request/accept").andExpect(status().isNotFound());
		for (int i = 0; i < 2; i++) {
			act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request/accept").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("CANCELLED"))
				.andExpect(jsonPath("$.data.closeReason").value("CANCEL_AGREED"))
				.andExpect(jsonPath("$.data.cancelRequest.status").value("ACCEPTED"));
		}

		// 요청은 취소로 끝나고 마감된 견적은 되살리지 않는다. 재요청으로 다시 모집한다.
		String base = "/api/projects/" + projectId + "/quote-requests/" + requestId;
		read(owner, base + "/offers").andExpect(jsonPath("$.data.requestStatus").value("CANCELLED"))
			.andExpect(jsonPath("$.data.stateCounts.closed").value(2));
		select(requestId, offerB).andExpect(jsonPath("$.error.code").value("QUOTE_STATE_409"));
		mockMvc.perform(json(post(base + "/re-request"), owner,
			"{\"createKey\":\"" + PartnerOfferIntegrationTest.key() + "\"}")).andExpect(status().isOk());
	}

	@Test
	void rejectedCancelKeepsConfirmationAndCanBeAskedAgain() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cancelRequest.requestedBy").value("COMPANY"));
		// 상대가 이미 취소를 요청했으면 새로 요청하지 않고 답한다.
		act(owner, matches(projectId) + matchId + "/cancel-request").andExpect(status().isConflict());
		for (int i = 0; i < 2; i++) {
			act(owner, matches(projectId) + matchId + "/cancel-request/reject").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("CONFIRMED"))
				.andExpect(jsonPath("$.data.cancelRequest.status").value("REJECTED"));
		}
		assertThat(requestStatus(requestId)).isEqualTo("MATCHED");
		act(owner, matches(projectId) + matchId + "/cancel-request").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cancelRequest.status").value("PENDING"));
		assertThat(jdbcTemplate.queryForList("SELECT type FROM moving_match_event ORDER BY id", String.class))
			.containsExactly("SELECT", "ACCEPT", "REQUEST_CANCEL", "REJECT_CANCEL", "REQUEST_CANCEL");
	}

	/** 양쪽이 동시에 취소를 요청하면 하나만 요청자가 되고 다른 쪽은 답하게 된다. */
	@RepeatedTest(3)
	void simultaneousCancelRequestsLeaveOne() throws Exception {
		long matchId = confirmed(publishedRequest());
		List<Integer> statuses = PartnerOfferIntegrationTest.together(2, i -> i == 0
			? act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request")
			: act(owner, matches(projectId) + matchId + "/cancel-request"));
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(stateOf(matchId)).isEqualTo("CANCEL_PENDING");
		assertThat(count("SELECT COUNT(*) FROM moving_match_event WHERE type = 'REQUEST_CANCEL'")).isEqualTo(1);
	}
}
