package com.naisa.domain.quote.controller;

import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.key;
import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.together;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** 업체가 견적을 바꾸는 순간과 요청자의 선택·다른 업체의 확정이 겹칠 때 */
class OfferChangeConcurrencyTest extends MatchTestSupport {

	/** 예전 화면에서 본 조건으로는 매칭이 생기지 않고, 최신 조건을 다시 확인하면 그 값으로 확정된다. */
	@Test
	void staleScreenCannotSelectAnOldPrice() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		update(partnerA, offerId, 1, offerBody(900_000)).andExpect(status().isOk());
		select(requestId, offerId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_REVISION_409"));
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isZero();
		select(owner, projectId, requestId, offerId, 2, key()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.offer.totalWon").value(1_100_000));
		withdraw(partnerA, offerId).andExpect(status().isOk());
		select(owner, projectId, requestId, offerId, 2, key()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_REVISION_409"));
	}

	/** 수정과 선택이 겹치면 선택은 막히거나, 성공했으면 요청자가 확인한 수정 전 금액으로 고정된다. */
	@RepeatedTest(5)
	void updateAndSelectNeverMixTerms() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		List<Integer> statuses = together(2, i -> i == 0 ? update(partnerA, offerId, 1, offerBody(900_000))
			: select(requestId, offerId));
		assertThat(statuses.getFirst()).isEqualTo(200);
		assertThat(statuses.getLast()).isIn(200, 409);
		List<Long> totals = jdbcTemplate.queryForList("SELECT offer_total_won FROM moving_match", Long.class);
		assertThat(totals).isEqualTo(statuses.getLast() == 200 ? List.of(1_000_000L) : List.of());
	}

	/** 철회와 선택이 겹치면 철회가 남고, 먼저 된 선택은 만료로 끝난다. */
	@RepeatedTest(5)
	void withdrawAndSelectLeaveNoPendingMatch() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		List<Integer> statuses = together(2, i -> i == 0 ? withdraw(partnerA, offerId) : select(requestId, offerId));
		assertThat(statuses.getFirst()).isEqualTo(200);
		assertThat(statuses.getLast()).isIn(200, 409);
		assertThat(count("SELECT COUNT(*) FROM moving_match WHERE state = 'PENDING'")).isZero();
		assertThat(count("SELECT COUNT(*) FROM moving_match WHERE state = 'EXPIRED'"))
			.isEqualTo(statuses.getLast() == 200 ? 1 : 0);
	}

	/**
	 * 한 업체의 철회와 다른 업체의 수락이 겹친다. 먼저 끝난 쪽에 따라 철회로 남거나 마감으로 막히며,
	 * 막힌 철회는 이력을 남기지 않는다.
	 */
	@RepeatedTest(10)
	void withdrawWhileAnotherCompanyAccepts() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerA);
		List<Integer> statuses = together(2, i -> i == 0 ? act(partnerA, PARTNER_MATCHES + matchId + "/accept")
			: withdraw(partnerB, offerB));
		assertThat(statuses.getFirst()).isEqualTo(200);
		assertThat(statuses.getLast()).isIn(200, 409);
		boolean withdrawn = statuses.getLast() == 200;
		assertThat(jdbcTemplate.queryForObject("SELECT status FROM quote_offer WHERE id = ?", String.class, offerB))
			.isEqualTo(withdrawn ? "WITHDRAWN" : "CLOSED");
		assertThat(count("SELECT COUNT(*) FROM quote_offer_revision WHERE offer_id = ?", offerB)).isEqualTo(withdrawn ? 2 : 1);
	}
}
