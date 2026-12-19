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

	/** 선택한 뒤 업체가 견적을 고쳐도 매칭은 선택 당시 조건을 보여 준다. */
	@Test
	void keepsOfferTermsChosenAtSelection() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		update(partnerA, offerId, 1, offerBody(2_000_000)).andExpect(status().isOk());
		String body = read(owner, matches(projectId) + matchId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.offer.revision").value(1))
			.andExpect(jsonPath("$.data.offer.baseWon").value(800_000))
			.andExpect(jsonPath("$.data.offer.totalWon").value(1_000_000))
			.andExpect(jsonPath("$.data.offer.details[0].amountWon").value(150_000))
			.andExpect(jsonPath("$.data.offer.conditionalExtras[0].condition").value("엘리베이터 사용 불가 시"))
			.andExpect(jsonPath("$.data.offer.includedServices.length()").value(2))
			.andExpect(jsonPath("$.data.offer.transport.crewCount").value(3))
			.andExpect(jsonPath("$.data.offer.validUntilDate").value(today().plusDays(5).toString()))
			.andExpect(jsonPath("$.data.move.schedule.moveDate").value(today().plusDays(10).toString()))
			.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("비밀로", "1201호", "06236", "010-1234-5678");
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

	@Test
	void ownerCancelsBeforeConfirmationAndChoosesAgain() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		String path = matches(projectId) + matchId + "/cancel-selection";
		act(member("편집", "EDITOR"), path).andExpect(status().isForbidden());
		for (int i = 0; i < 2; i++) {
			act(owner, path).andExpect(status().isOk()).andExpect(jsonPath("$.data.state").value("CANCELLED"))
				.andExpect(jsonPath("$.data.closeReason").value("SELECTION_CANCELLED"));
		}
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isConflict());
		// 선택을 취소한 견적은 다시 고를 수 있다.
		long again = selected(requestId, offerId);
		act(partnerA, PARTNER_MATCHES + again + "/accept").andExpect(status().isOk());
		act(owner, matches(projectId) + again + "/cancel-selection").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_STATE_409"));
	}
}
