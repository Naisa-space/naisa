package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 모집 → 선택 → 확정 동안 업체가 받는 모든 응답에 고객 정보와 다른 업체의 견적이 섞이지 않는지 */
class PartnerPrivacyTest extends MatchTestSupport {

	private static final String[] CUSTOMER = {"비밀", "1201호", "06236", "13529", "이사고객", "99998888", "9999-8888", "소유자"};

	@Test
	void partnerResponsesNeverCarryCustomerOrRivalData() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 811_000);
		long offerB = submitted(partnerB, requestId, 622_000);
		assertPrivate(partnerA, requestId, offerA, "622000", "822000", "나이사");
		assertPrivate(partnerB, requestId, offerB, "811000", "1011000", "가이사");

		long matchId = selected(requestId, offerA);
		assertPrivate(partnerA, requestId, offerA, "622000", "822000", "나이사");
		assertPrivate(partnerB, requestId, offerB, "811000", "1011000", "가이사");
		assertThat(body(partnerA, PARTNER_MATCHES + matchId)).doesNotContain(CUSTOMER);

		// 확정돼도 고르지 않은 업체는 어느 업체와 얼마에 확정됐는지 알 수 없고, 요청 상세도 닫힌다.
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		assertThat(body(partnerB, OFFERS) + body(partnerB, OFFERS + "/" + offerB) + body(partnerB, "/api/partner/matches")
			+ body(partnerB, "/api/notifications")).doesNotContain(CUSTOMER).doesNotContain("811000", "1011000", "가이사");
		for (String path : List.of("", "/inventory", "/layout")) {
			read(partnerB, REQUESTS + "/" + requestId + path).andExpect(status().isNotFound());
		}
		read(partnerB, "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers")
			.andExpect(status().isForbidden());
	}

	private void assertPrivate(AppUser partner, long requestId, long offerId, String... rival) throws Exception {
		StringBuilder seen = new StringBuilder();
		for (String path : List.of(REQUESTS, REQUESTS + "/" + requestId, REQUESTS + "/" + requestId + "/inventory",
			REQUESTS + "/" + requestId + "/layout", OFFERS, OFFERS + "/" + offerId, OFFERS + "/" + offerId + "/revisions",
			"/api/partner/matches", "/api/notifications")) {
			seen.append(body(partner, path));
		}
		assertThat(seen).doesNotContain(CUSTOMER).doesNotContain(rival);
	}

	private String body(AppUser user, String path) throws Exception {
		return read(user, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}
}
