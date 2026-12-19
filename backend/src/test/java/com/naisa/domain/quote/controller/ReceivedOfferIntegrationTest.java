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
