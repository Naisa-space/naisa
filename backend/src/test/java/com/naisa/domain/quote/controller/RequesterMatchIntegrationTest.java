package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 요청자의 업체 선택 */
class RequesterMatchIntegrationTest extends MatchTestSupport {

	@Test
	void ownerSelectsValidOfferOnce() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		String key = PartnerOfferIntegrationTest.key();
		long matchId = data(select(owner, projectId, requestId, offerA, 1, key).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("PENDING"))
			.andExpect(jsonPath("$.data.company.name").value("가이사"))
			.andExpect(jsonPath("$.data.actions[0]").value("CANCEL_SELECTION"))).get("id").asLong();

		// 응답을 못 받고 다시 보내도 하나다. 다른 선택은 먼저 고른 매칭이 끝나야 한다.
		select(owner, projectId, requestId, offerA, 1, key).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(matchId));
		select(requestId, offerB).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_ACTIVE_409"));
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM moving_match_event")).isEqualTo(1);
	}

	@Test
	void changedOfferMustBeReviewedAgain() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		update(partnerA, offerId, 1, offerBody(900_000)).andExpect(status().isOk());
		select(requestId, offerId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_REVISION_409"));
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isZero();
		read(owner, "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers/" + offerId)
			.andExpect(jsonPath("$.data.revision").value(2));
		select(owner, projectId, requestId, offerId, 2, PartnerOfferIntegrationTest.key()).andExpect(status().isOk());
	}

	@Test
	void rejectsUnavailableOffers() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		withdraw(partnerA, offerA).andExpect(status().isOk());
		select(owner, projectId, requestId, offerA, 2, PartnerOfferIntegrationTest.key())
			.andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		setCompany(partnerB, "service_status", "SUSPENDED");
		select(requestId, offerB).andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		setCompany(partnerB, "service_status", "ACTIVE");
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", offerB);
		select(requestId, offerB).andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		select(requestId, 999_999).andExpect(status().isNotFound());

		Long other = createProject(owner);
		long foreign = submitted(partnerA, publishedRequest(other, "SEOUL", HOME, 10), 800_000);
		select(requestId, foreign).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("OFFER_404"));
		select(owner, other, requestId, offerB, 1, PartnerOfferIntegrationTest.key()).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("QUOTE_404"));
		select(owner, projectId, requestId, offerB, 1, "not-uuid").andExpect(status().isBadRequest());
	}

	@Test
	void onlyOwnerSelectsAndMembersRead() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		AppUser editor = member("편집", "EDITOR");
		for (AppUser user : new AppUser[] {editor, partnerA}) {
			select(user, projectId, requestId, offerId, 1, PartnerOfferIntegrationTest.key()).andExpect(status().isForbidden());
		}
		long matchId = selected(requestId, offerId);
		read(editor, matches(projectId) + matchId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.actions.length()").value(0));
		read(partnerA, matches(projectId) + matchId).andExpect(status().isForbidden());
		read(owner, matches(createProject(owner)) + matchId).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MATCH_404"));
	}
}
