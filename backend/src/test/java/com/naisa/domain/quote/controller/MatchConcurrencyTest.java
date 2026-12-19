package com.naisa.domain.quote.controller;

import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.key;
import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.together;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/** 겹친 요청에도 매칭 결과가 하나로 정해지는지 */
class MatchConcurrencyTest extends MatchTestSupport {

	@Test
	void onlyOneSelectionSurvives() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		List<Integer> statuses = together(6, i -> select(owner, projectId, requestId, i % 2 == 0 ? offerA : offerB, 1, key()));
		assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM moving_match_event")).isEqualTo(1);
	}

	@Test
	void sameKeyCreatesOneMatch() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		String key = key();
		assertThat(together(6, i -> select(owner, projectId, requestId, offerId, 1, key))).containsOnly(200);
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isEqualTo(1);
	}

	/** 서비스 잠금을 거치지 않아도 DB가 두 번째 진행 중 매칭을 막는다. */
	@Test
	void databaseAllowsOneOccupyingMatch() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		String copy = """
			INSERT INTO moving_match (project_id, request_id, offer_id, offer_revision, offer_total_won, offer_valid_until,
			  offer_content, select_key, state, selected_by, selected_at, updated_at)
			SELECT project_id, request_id, offer_id, offer_revision, offer_total_won, offer_valid_until, offer_content, ?, ?,
			  selected_by, selected_at, updated_at FROM moving_match WHERE id = ?""";
		assertThatThrownBy(() -> jdbcTemplate.update(copy, key(), "PENDING", matchId)).isInstanceOf(DuplicateKeyException.class);
		assertThat(jdbcTemplate.update(copy, key(), "REJECTED", matchId)).isEqualTo(1);
	}

	@Test
	void repeatedAcceptConfirmsOnce() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		assertThat(together(6, i -> act(partnerA, PARTNER_MATCHES + matchId + "/accept"))).containsOnly(200);
		assertThat(count("SELECT COUNT(*) FROM moving_match_event WHERE type = 'ACCEPT'")).isEqualTo(1);
	}

	@RepeatedTest(3)
	void acceptAndRejectSettleOnOne() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		List<Integer> statuses = together(2, i -> act(partnerA, PARTNER_MATCHES + matchId + (i == 0 ? "/accept" : "/reject")));
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		boolean accepted = statuses.getFirst() == 200;
		assertThat(stateOf(matchId)).isEqualTo(accepted ? "CONFIRMED" : "REJECTED");
		assertThat(requestStatus(requestId)).isEqualTo(accepted ? "MATCHED" : "OPEN");
	}

	@RepeatedTest(3)
	void acceptAndCancelSelectionSettleOnOne() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		List<Integer> statuses = together(2, i -> i == 0 ? act(partnerA, PARTNER_MATCHES + matchId + "/accept")
			: act(owner, matches(projectId) + matchId + "/cancel-selection"));
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(stateOf(matchId)).isEqualTo(statuses.getFirst() == 200 ? "CONFIRMED" : "CANCELLED");
	}

	/** 수락과 요청 취소가 겹치면 먼저 처리된 쪽만 남는다. */
	@RepeatedTest(3)
	void acceptAndRequestCancelSettleOnOne() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		String cancel = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/cancel";
		List<Integer> statuses = together(2, i -> i == 0 ? act(partnerA, PARTNER_MATCHES + matchId + "/accept") : act(owner, cancel));
		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		boolean accepted = statuses.getFirst() == 200;
		assertThat(stateOf(matchId)).isEqualTo(accepted ? "CONFIRMED" : "CANCELLED");
		assertThat(requestStatus(requestId)).isEqualTo(accepted ? "MATCHED" : "CANCELLED");
	}

	@Test
	void withdrawnOfferEndsPendingMatch() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		withdraw(partnerA, offerId).andExpect(status().isOk());
		read(owner, matches(projectId) + matchId).andExpect(jsonPath("$.data.state").value("EXPIRED"))
			.andExpect(jsonPath("$.data.closeReason").value("OFFER_WITHDRAWN"));
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isConflict());
	}

	/** 기준은 선택 당시 유효기간이다. 지나면 수락할 수 없고 요청자는 다른 견적을 고를 수 있다. */
	@Test
	void expiredSelectionCannotBeAccepted() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerA);
		jdbcTemplate.update("UPDATE moving_match SET offer_valid_until = TIMESTAMP '2020-01-01 00:00:00'");
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_STATE_409"));
		select(requestId, offerB).andExpect(status().isOk());
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(jsonPath("$.data.state").value("EXPIRED"))
			.andExpect(jsonPath("$.data.closeReason").value("OFFER_EXPIRED"));
	}

	@Test
	void activeMatchBlocksNewRequestAndProjectDeletion() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		jdbcTemplate.update("UPDATE quote_request SET status = 'CLOSED' WHERE id = ?", requestId);
		String base = "/api/projects/" + projectId + "/quote-requests";
		for (String path : List.of(base, base + "/" + requestId + "/re-request")) {
			mockMvc.perform(json(post(path), owner, "{\"createKey\":\"" + key() + "\"}")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.error.code").value("MATCH_ACTIVE_409"));
		}
		mockMvc.perform(bearer(delete("/api/projects/" + projectId), owner).with(csrf())).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_ACTIVE_409"));
		act(partnerA, PARTNER_MATCHES + matchId + "/reject").andExpect(status().isOk());
		mockMvc.perform(bearer(delete("/api/projects/" + projectId), owner).with(csrf())).andExpect(status().is2xxSuccessful());
	}

	String requestStatus(long requestId) {
		return jdbcTemplate.queryForObject("SELECT status FROM quote_request WHERE id = ?", String.class, requestId);
	}
}
