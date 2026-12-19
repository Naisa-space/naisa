package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 요청자가 받은 견적 조회 */
class ReceivedOfferIntegrationTest extends PartnerQuoteTestSupport {

	String offers(long requestId) {
		return offers(projectId, requestId);
	}

	static String offers(Long project, long requestId) {
		return "/api/projects/" + project + "/quote-requests/" + requestId + "/offers";
	}

	@Test
	void listsOffersWithPublicFieldsOnly() throws Exception {
		long requestId = publishedRequest();
		read(owner, offers(requestId)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.requestStatus").value("OPEN"))
			.andExpect(jsonPath("$.data.stats.validCount").value(0))
			.andExpect(jsonPath("$.data.stats.minWon").isEmpty())
			.andExpect(jsonPath("$.data.offers.length()").value(0));
		long offerA = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);

		String body = read(owner, offers(requestId)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.offers.length()").value(2))
			.andExpect(jsonPath("$.data.offers[?(@.id == " + offerA + ")].company.name").value("가이사"))
			.andExpect(jsonPath("$.data.offers[?(@.id == " + offerA + ")].totalWon").value(1_000_000))
			.andExpect(jsonPath("$.data.offers[?(@.id == " + offerA + ")].conditionalExtraCount").value(1))
			.andExpect(jsonPath("$.data.offers[?(@.id == " + offerA + ")].transport.crewCount").value(3))
			.andExpect(jsonPath("$.data.offers[0].includedServices.length()").value(2))
			.andExpect(jsonPath("$.data.offers[0].company.rating").isEmpty())
			.andExpect(jsonPath("$.data.offers[0].state").value("VALID"))
			.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("010-1234-5678", "submitKey", "companyId", "submittedBy", "businessNumber",
			"revision");
	}

	@Test
	void detailKeepsCostKindsApartAndBelongsToTheRequest() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		read(owner, offers(requestId) + "/" + offerId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.company.name").value("가이사"))
			.andExpect(jsonPath("$.data.baseWon").value(800_000))
			.andExpect(jsonPath("$.data.details[0].amountWon").value(150_000))
			.andExpect(jsonPath("$.data.fixedExtras[0].amountWon").value(50_000))
			.andExpect(jsonPath("$.data.totalWon").value(1_000_000))
			.andExpect(jsonPath("$.data.conditionalExtras[0].amountWon").value(120_000))
			.andExpect(jsonPath("$.data.conditionalExtras[0].condition").value("엘리베이터 사용 불가 시"));

		Long other = createProject(owner);
		long otherRequest = publishedRequest(other, "SEOUL", HOME, 10);
		read(owner, offers(other, otherRequest) + "/" + offerId).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("OFFER_404"));
		read(owner, offers(requestId) + "/999999").andExpect(status().isNotFound());
	}

	@Test
	void comparesChosenOffersOfOneRequest() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		String compare = offers(requestId) + "/compare?offerIds=";
		read(owner, compare + offerB + "," + offerA + "," + offerB).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].id").value(offerB)).andExpect(jsonPath("$.data[0].company.name").value("나이사"))
			.andExpect(jsonPath("$.data[0].totalWon").value(900_000))
			.andExpect(jsonPath("$.data[1].conditionalExtras.length()").value(1))
			.andExpect(jsonPath("$.data[1].transport.vehicleSize").value("TON_5"))
			.andExpect(jsonPath("$.data[1].includedServices.length()").value(2));
		for (String ids : new String[] {"" + offerA, offerA + "," + offerA, "1,2,3,4,5", "a,b", ""}) {
			read(owner, compare + ids).andExpect(status().isBadRequest());
		}

		Long other = createProject(owner);
		long foreign = submitted(partnerA, publishedRequest(other, "SEOUL", HOME, 10), 800_000);
		read(owner, compare + offerA + "," + foreign).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("OFFER_404"));
	}

	@Test
	void statsUseOnlyValidConfirmedTotals() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		long offerC = submitted(partner("다이사", java.util.List.of("SEOUL"), java.util.List.of()), requestId, 100_000);
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.stats.validCount").value(3))
			.andExpect(jsonPath("$.data.stats.minWon").value(300_000))
			.andExpect(jsonPath("$.data.stats.maxWon").value(1_000_000))
			.andExpect(jsonPath("$.data.stats.averageWon").value(733_333));
		// 만료한 최저가는 최저·최고·평균에서 함께 빠진다.
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", offerC);
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.offers.length()").value(3))
			.andExpect(jsonPath("$.data.stats.validCount").value(2))
			.andExpect(jsonPath("$.data.stats.minWon").value(900_000))
			.andExpect(jsonPath("$.data.stats.averageWon").value(950_000));
	}

	@Test
	void sortsByRequestedKey() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 700_000);
		long offerB = submitted(partnerB, requestId, 800_000);
		jdbcTemplate.update("UPDATE quote_offer SET submitted_at = TIMESTAMP '2026-01-01 00:00:00' WHERE id = ?", offerA);
		for (String sort : new String[] {"", "?sort=PRICE", "?sort=RATING"}) {
			read(owner, offers(requestId) + sort).andExpect(jsonPath("$.data.offers[0].id").value(offerA));
		}
		read(owner, offers(requestId) + "?sort=SUBMITTED").andExpect(jsonPath("$.data.offers[0].id").value(offerB));
		read(owner, offers(requestId) + "?sort=COMPANY").andExpect(status().isBadRequest());
	}

	@Test
	void keepsExpiredAndWithdrawnOffersApartFromRequestState() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 100_000);
		long offerB = submitted(partnerB, requestId, 800_000);
		withdraw(partnerA, offerA).andExpect(status().isOk());
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.requestStatus").value("OPEN"))
			.andExpect(jsonPath("$.data.stateCounts.valid").value(1))
			.andExpect(jsonPath("$.data.stateCounts.withdrawn").value(1))
			.andExpect(jsonPath("$.data.stats.minWon").value(1_000_000))
			.andExpect(jsonPath("$.data.offers[0].id").value(offerB))
			.andExpect(jsonPath("$.data.offers[0].withdrawnAt").isEmpty())
			.andExpect(jsonPath("$.data.offers[1].state").value("WITHDRAWN"))
			.andExpect(jsonPath("$.data.offers[1].withdrawnAt").isNotEmpty())
			.andExpect(jsonPath("$.data.offers[1].withdrawReason").doesNotExist());

		// 모집이 끝나도 유효기간이 남은 견적은 유효하고, 유효기간이 지나면 만료다.
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", requestId);
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.requestStatus").value("CLOSED"))
			.andExpect(jsonPath("$.data.offers[0].state").value("VALID"));
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", offerB);
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.stateCounts.expired").value(1))
			.andExpect(jsonPath("$.data.stats.validCount").value(0))
			.andExpect(jsonPath("$.data.stats.averageWon").isEmpty());
		read(owner, offers(requestId) + "/" + offerB).andExpect(jsonPath("$.data.state").value("EXPIRED"));
		read(owner, offers(requestId) + "/compare?offerIds=" + offerA + "," + offerB).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].state").value("WITHDRAWN"));
	}

	@Test
	void favoritesBelongToEachUserAndIgnoreRepeats() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		String favorite = offers(requestId) + "/" + offerId + "/favorite";
		AppUser viewer = viewer();

		assertThat(PartnerOfferIntegrationTest.together(6, i -> mockMvc.perform(bearer(put(favorite), owner).with(csrf()))))
			.containsOnly(200);
		assertThat(count("SELECT COUNT(*) FROM quote_offer_favorite")).isEqualTo(1);
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.offers[0].favorite").value(true));
		read(owner, offers(requestId) + "/" + offerId).andExpect(jsonPath("$.data.favorite").value(true));
		read(viewer, offers(requestId)).andExpect(jsonPath("$.data.offers[0].favorite").value(false));

		mockMvc.perform(bearer(put(favorite), viewer).with(csrf())).andExpect(status().isOk());
		for (int i = 0; i < 2; i++) {
			mockMvc.perform(bearer(delete(favorite), owner).with(csrf())).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.favorite").value(false));
		}
		read(owner, offers(requestId)).andExpect(jsonPath("$.data.offers[0].favorite").value(false));
		read(viewer, offers(requestId)).andExpect(jsonPath("$.data.offers[0].favorite").value(true));

		mockMvc.perform(bearer(put(offers(requestId) + "/999999/favorite"), owner).with(csrf()))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("OFFER_404"));
		mockMvc.perform(bearer(put(favorite), owner)).andExpect(status().isForbidden());
	}

	/** 보기 권한으로 참여한 회원 */
	AppUser viewer() {
		AppUser viewer = completedUser("보기");
		jdbcTemplate.update(
			"INSERT INTO project_member (project_id, user_id, role, joined_at) VALUES (?, ?, 'VIEWER', CURRENT_TIMESTAMP)",
			projectId, viewer.getId());
		return viewer;
	}

	@Test
	void onlyProjectMembersReadOffersOfThatRequest() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 800_000);
		AppUser stranger = completedUser("외부인");
		// 참여자가 아니면 견적을 낸 업체라도 요청자용 목록을 볼 수 없다.
		for (AppUser user : new AppUser[] {stranger, partnerA}) {
			assertThat(read(user, offers(requestId)).andReturn().getResponse().getStatus()).isIn(403, 404);
		}
		read(viewer(), offers(requestId)).andExpect(status().isOk()).andExpect(jsonPath("$.data.offers.length()").value(1));
		Long other = createProject(owner);
		read(owner, offers(other, requestId)).andExpect(status().isNotFound());
	}
}
