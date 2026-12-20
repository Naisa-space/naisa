package com.naisa.domain.quote.controller;

import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.key;
import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.together;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;

/** 같은 프로젝트에 마감된 요청과 새 요청이 함께 유효한 견적을 가질 때에도 최종 매칭은 하나다. */
class ProjectMatchConcurrencyTest extends MatchTestSupport {

	@RepeatedTest(3)
	void differentRequestsOfOneProjectShareOneMatch() throws Exception {
		long closed = publishedRequest();
		long offerA = submitted(partnerA, closed, 800_000);
		long rivalA = submitted(partnerB, closed, 750_000);
		jdbcTemplate.update("UPDATE quote_request SET status = 'CLOSED' WHERE id = ?", closed);
		long open = publishedRequest();
		long offerB = submitted(partnerB, open, 700_000);
		long rivalB = submitted(partnerA, open, 650_000);

		List<Integer> selections = together(6, i -> i % 2 == 0 ? select(owner, projectId, closed, offerA, 1, key())
			: select(owner, projectId, open, offerB, 1, key()));
		assertThat(selections).containsOnly(200, 409).containsOnlyOnce(200);
		long matchId = jdbcTemplate.queryForObject("SELECT id FROM moving_match", Long.class);
		boolean first = count("SELECT COUNT(*) FROM moving_match WHERE request_id = ?", closed) == 1;
		long matchedRequest = first ? closed : open;

		// 고른 업체가 여러 번 수락하는 동안 요청자는 다른 요청의 업체를 계속 고르려 한다.
		List<Integer> results = together(6, i -> i % 2 == 0
			? act(first ? partnerA : partnerB, PARTNER_MATCHES + matchId + "/accept")
			: select(owner, projectId, first ? open : closed, first ? offerB : offerA, 1, key()));
		for (int i = 0; i < results.size(); i++) assertThat(results.get(i)).isEqualTo(i % 2 == 0 ? 200 : 409);

		assertThat(count("SELECT COUNT(*) FROM moving_match")).isEqualTo(1);
		assertThat(stateOf(matchId)).isEqualTo("CONFIRMED");
		assertThat(requestStatus(matchedRequest)).isEqualTo("MATCHED");
		assertThat(requestStatus(first ? open : closed)).isEqualTo(first ? "OPEN" : "CLOSED");
		assertThat(offerStatus(first ? offerA : offerB)).isEqualTo("MATCHED");
		assertThat(offerStatus(first ? rivalA : rivalB)).isEqualTo("CLOSED");
		assertThat(count("SELECT COUNT(*) FROM moving_match_event WHERE type = 'ACCEPT'")).isEqualTo(1);
		read(owner, matches(projectId) + matchId).andExpect(status().isOk());
	}

	private String offerStatus(long offerId) {
		return jdbcTemplate.queryForObject("SELECT status FROM quote_offer WHERE id = ?", String.class, offerId);
	}
}
