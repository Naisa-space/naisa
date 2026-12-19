package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
	void onlyProjectMembersReadOffersOfThatRequest() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 800_000);
		AppUser stranger = completedUser("외부인");
		// 참여자가 아니면 견적을 낸 업체라도 요청자용 목록을 볼 수 없다.
		for (AppUser user : new AppUser[] {stranger, partnerA}) {
			assertThat(read(user, offers(requestId)).andReturn().getResponse().getStatus()).isIn(403, 404);
		}
		AppUser viewer = completedUser("보기");
		jdbcTemplate.update("INSERT INTO project_member (project_id, user_id, role, joined_at) VALUES (?, ?, 'VIEWER', CURRENT_TIMESTAMP)",
			projectId, viewer.getId());
		read(viewer, offers(requestId)).andExpect(status().isOk()).andExpect(jsonPath("$.data.offers.length()").value(1));
		Long other = createProject(owner);
		read(owner, offers(other, requestId)).andExpect(status().isNotFound());
	}
}
