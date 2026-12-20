package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** 관리자 견적 요청·제출 현황 */
class AdminQuoteTest extends AdminOperationTestSupport {

	static final String ADMIN_REQUESTS = "/api/admin/quote-requests";
	static final String ADMIN_OFFERS = "/api/admin/quote-offers";

	@Test
	void listsRequestsAndOffersByStateCompanyAndKeyword() throws Exception {
		long first = publishedRequest();
		long offerA = submitted(partnerA, first, 800_000);
		long offerB = submitted(partnerB, first, 700_000);
		withdraw(partnerB, offerB).andExpect(status().isOk());
		long second = publishedRequest(createProject(owner), "SEOUL", HOME, 10);

		read(admin, ADMIN_REQUESTS).andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].id").value(second))
			.andExpect(jsonPath("$.data.content[1].offerCount").value(2));
		expectTotal(ADMIN_REQUESTS + "?status=OPEN", 2);
		expectTotal(ADMIN_REQUESTS + "?status=MATCHED", 0);
		expectTotal(ADMIN_REQUESTS + "?companyId=" + companyId(partnerA), 1);
		expectTotal(ADMIN_REQUESTS + "?q=가이사", 1);
		expectTotal(ADMIN_REQUESTS + "?q=" + second, 1);
		expectTotal(ADMIN_REQUESTS + "?size=1&page=1", 2);

		expectTotal(ADMIN_OFFERS, 2);
		read(admin, ADMIN_OFFERS + "?state=VALID").andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(offerA))
			.andExpect(jsonPath("$.data.content[0].companyName").value("가이사"))
			.andExpect(jsonPath("$.data.content[0].totalWon").value(1_000_000));
		expectTotal(ADMIN_OFFERS + "?state=WITHDRAWN&q=나이사", 1);
		setTime("quote_offer", "valid_until", offerA, "2020-01-01T00:00:00");
		expectTotal(ADMIN_OFFERS + "?state=VALID", 0);
		expectTotal(ADMIN_OFFERS + "?state=EXPIRED&companyId=" + companyId(partnerA), 1);
	}

	/** 작성 중이거나 게시 전에 취소한 요청은 없는 것으로 답한다. */
	@Test
	void draftsAreNotShown() throws Exception {
		long requestId = publishedRequest();
		jdbcTemplate.update("UPDATE quote_request SET status = 'DRAFT', published_at = NULL WHERE id = ?", requestId);
		expectTotal(ADMIN_REQUESTS, 0);
		read(admin, ADMIN_REQUESTS + "/" + requestId).andExpect(status().isNotFound());
		read(admin, ADMIN_REQUESTS + "?status=DRAFT").andExpect(status().isBadRequest());
	}

	/** 주소·요청 사항·프로젝트 이름·연락처는 목록과 상세 어디에도 없다. */
	@Test
	void responsesCarryNoPersonalInformation() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 800_000);
		read(admin, ADMIN_REQUESTS + "/" + requestId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.fromRegion").value("SEOUL"))
			.andExpect(jsonPath("$.data.schedule.preferredTime").value("MORNING"))
			.andExpect(jsonPath("$.data.offers.length()").value(1));
		for (String path : new String[] { ADMIN_REQUESTS, ADMIN_REQUESTS + "/" + requestId, ADMIN_OFFERS }) {
			assertThat(read(admin, path).andReturn().getResponse().getContentAsString())
				.doesNotContain("비밀", "06236", "1201호", "피아노", "소유자", "010-1234-5678");
		}
	}

	/** 기간은 한국 날짜의 0시부터 다음 날 0시 전까지다. */
	@Test
	void periodUsesKoreanDates() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		String march = "?from=2026-03-01&to=2026-03-31";
		for (String[] bound : new String[][] { { "2026-02-28T14:59:59.999", "0" }, { "2026-02-28T15:00:00", "1" },
			{ "2026-03-31T14:59:59.999", "1" }, { "2026-03-31T15:00:00", "0" } }) {
			setTime("quote_request", "published_at", requestId, bound[0]);
			setTime("quote_offer", "submitted_at", offerId, bound[0]);
			expectTotal(ADMIN_REQUESTS + march, Integer.parseInt(bound[1]));
			expectTotal(ADMIN_OFFERS + march, Integer.parseInt(bound[1]));
		}
		read(admin, ADMIN_REQUESTS + "?from=2026-03-02&to=2026-03-01").andExpect(status().isBadRequest());
	}
}
