package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

/** 매칭이 깨진 뒤 요청·견적·열람 권한이 다음 업체를 고를 수 있는 상태로 돌아오는지 */
class MatchRecoveryTest extends MatchTestSupport {

	/** 확정 전에 깨지면 같은 요청의 다른 견적을 바로 고른다. 거절한 업체의 견적만 다시 고를 수 없다. */
	@Test
	void requesterMovesToAnotherOfferBeforeConfirmation() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		long cancelled = selected(requestId, offerA);
		act(owner, matches(projectId) + cancelled + "/cancel-selection").andExpect(status().isOk());
		long rejected = selected(requestId, offerA);
		act(partnerA, PARTNER_MATCHES + rejected + "/reject").andExpect(status().isOk());
		select(requestId, offerA).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		assertThat(requestStatus(requestId)).isEqualTo("OPEN");
		assertThat(count("SELECT COUNT(*) FROM quote_offer WHERE status = 'SUBMITTED'")).isEqualTo(2);
		for (long ended : List.of(cancelled, rejected)) closedSite(ended);

		long matchId = selected(requestId, offerB);
		act(partnerB, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		read(partnerB, PARTNER_MATCHES + matchId + "/contact").andExpect(status().isOk());
		assertThat(stateOf(cancelled)).isEqualTo("CANCELLED");
		assertThat(stateOf(rejected)).isEqualTo("REJECTED");
	}

	/** 확정 뒤 동의로 취소하면 요청이 끝난다. 재요청을 게시해 새 견적으로 끝까지 진행할 수 있고, 이전 업체의 열람은 닫힌 채다. */
	@Test
	void agreedCancelIsFollowedByANewRequest() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request").andExpect(status().isOk());
		act(owner, matches(projectId) + matchId + "/cancel-request/accept").andExpect(status().isOk());
		assertThat(requestStatus(requestId)).isEqualTo("CANCELLED");
		closedSite(matchId);
		read(partnerA, REQUESTS + "/" + requestId).andExpect(status().isNotFound());

		String base = "/api/projects/" + projectId + "/quote-requests/";
		long next = data(mockMvc.perform(json(post(base + requestId + "/re-request"), owner,
			"{\"createKey\":\"" + PartnerOfferIntegrationTest.key() + "\"}")).andExpect(status().isOk())).get("id").asLong();
		mockMvc.perform(bearer(post(base + next + "/publish"), owner).with(csrf())).andExpect(status().isOk());
		long again = selected(next, submitted(partnerB, next, 700_000));
		for (String action : List.of("/accept", "/start", "/complete")) {
			act(partnerB, PARTNER_MATCHES + again + action).andExpect(status().isOk());
		}
		assertThat(stateOf(again)).isEqualTo("COMPLETED");
		assertThat(stateOf(matchId)).isEqualTo("CANCELLED");
		closedSite(matchId);
	}

	/** partnerA의 끝난 매칭: 연락처·배치도가 서버에서 막히고 저장된 연락처도 지워졌다. */
	private void closedSite(long matchId) throws Exception {
		for (String path : List.of("/contact", "/layout")) {
			read(partnerA, PARTNER_MATCHES + matchId + path).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.code").value("MATCH_CONTACT_403"));
		}
		read(owner, matches(projectId) + matchId + "/contact").andExpect(status().isForbidden());
		assertThat(count("SELECT COUNT(*) FROM moving_match WHERE id = ? AND contact_phone IS NOT NULL", matchId)).isZero();
	}
}
