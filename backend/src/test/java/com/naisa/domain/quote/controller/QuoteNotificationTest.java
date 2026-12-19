package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 견적·매칭 사건이 누구에게 어떤 화면으로 가는 알림을 남기는지 */
class QuoteNotificationTest extends MatchTestSupport {

	@Test
	void publishedRequestReachesEligibleCompaniesOnce() throws Exception {
		AppUser jeju = partner("제주이사", List.of("JEJU"), List.of());
		AppUser closed = partner("휴업이사", List.of("SEOUL"), List.of());
		AppUser suspended = partner("정지이사", List.of("SEOUL"), List.of());
		setCompany(closed, "business_status", "PAUSED");
		setCompany(suspended, "service_status", "SUSPENDED");
		long requestId = publishedRequest();
		mockMvc.perform(bearer(post("/api/projects/" + projectId + "/quote-requests/" + requestId + "/publish"), owner)
			.with(csrf())).andExpect(status().isOk());
		for (AppUser company : List.of(partnerA, partnerB)) {
			Map<String, Object> row = only(company, "QUOTE_REQUEST_RECEIVED");
			assertThat(row).containsEntry("SCREEN", "PARTNER_REQUEST").containsEntry("REQUEST_ID", requestId)
				.containsEntry("PROJECT_ID", null);
			assertThat(row.get("BODY").toString()).startsWith("서울특별시 → 경기도").doesNotContain("비밀로", "1201호");
		}
		for (AppUser other : List.of(jeju, closed, suspended, owner)) assertThat(typesOf(other)).isEmpty();
	}

	@Test
	void submittedOfferReachesTheProjectOwnerOnce() throws Exception {
		AppUser editor = member("편집자", "EDITOR");
		long requestId = publishedRequest();
		String key = PartnerOfferIntegrationTest.key();
		for (int i = 0; i < 2; i++) submit(partnerA, requestId, key, offerBody(800_000)).andExpect(status().isOk());
		Map<String, Object> row = only(owner, "OFFER_RECEIVED");
		assertThat(row).containsEntry("SCREEN", "OFFER").containsEntry("PROJECT_ID", projectId)
			.containsEntry("REQUEST_ID", requestId).containsEntry("BODY", "가이사의 견적 1,000,000원");
		assertThat(typesOf(editor)).isEmpty();
		submitted(partnerB, requestId, 700_000);
		assertThat(typesOf(owner)).containsExactly("OFFER_RECEIVED", "OFFER_RECEIVED");
	}

	@Test
	void selectionReachesOnlyTheChosenCompany() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		String key = PartnerOfferIntegrationTest.key();
		for (int i = 0; i < 2; i++) select(owner, projectId, requestId, offerId, 1, key).andExpect(status().isOk());
		Map<String, Object> row = only(partnerA, "MATCH_REQUESTED");
		assertThat(row).containsEntry("SCREEN", "PARTNER_MATCH").containsEntry("PROJECT_ID", null);
		assertThat(row.get("MATCH_ID")).isNotNull();
		assertThat(row.get("BODY").toString()).doesNotContain("이사고객", "01099998888");
		assertThat(typesOf(partnerB)).containsExactly("QUOTE_REQUEST_RECEIVED");
	}

	/** 받은 알림 종류(먼저 온 순) */
	List<String> typesOf(AppUser user) {
		return jdbcTemplate.queryForList("SELECT type FROM service_notification WHERE recipient_id = ? ORDER BY id",
			String.class, user.getId());
	}

	/** 그 종류의 알림이 하나뿐인지 확인하고 돌려준다. */
	Map<String, Object> only(AppUser user, String type) {
		return jdbcTemplate.queryForMap("SELECT * FROM service_notification WHERE recipient_id = ? AND type = ?",
			user.getId(), type);
	}
}
