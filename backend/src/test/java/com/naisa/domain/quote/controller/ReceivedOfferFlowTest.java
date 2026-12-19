package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.naisa.domain.user.domain.AppUser;

/** 요청 게시부터 비교·관심·철회까지의 흐름과 모든 받은 견적 경로의 접근 권한 */
class ReceivedOfferFlowTest extends PartnerQuoteTestSupport {

	private String offers(Long project, long requestId) {
		return "/api/projects/" + project + "/quote-requests/" + requestId + "/offers";
	}

	@Test
	void publishSubmitUpdateCompareFavoriteWithdraw() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 900_000);
		String base = offers(projectId, requestId);
		update(partnerB, offerB, 1, offerBody(600_000)).andExpect(status().isOk());

		read(owner, base).andExpect(jsonPath("$.data.offers[0].id").value(offerB))
			.andExpect(jsonPath("$.data.stats.minWon").value(800_000))
			.andExpect(jsonPath("$.data.stats.averageWon").value(900_000));
		read(owner, base + "/compare?offerIds=" + offerA + "," + offerB)
			.andExpect(jsonPath("$.data[0].totalWon").value(1_000_000))
			.andExpect(jsonPath("$.data[1].baseWon").value(600_000));
		mockMvc.perform(bearer(put(base + "/" + offerB + "/favorite"), owner).with(csrf())).andExpect(status().isOk());

		withdraw(partnerB, offerB).andExpect(status().isOk());
		read(owner, base).andExpect(jsonPath("$.data.offers[0].id").value(offerA))
			.andExpect(jsonPath("$.data.offers[1].state").value("WITHDRAWN"))
			.andExpect(jsonPath("$.data.offers[1].favorite").value(true))
			.andExpect(jsonPath("$.data.stats.validCount").value(1))
			.andExpect(jsonPath("$.data.stats.minWon").value(1_000_000))
			.andExpect(jsonPath("$.data.stats.maxWon").value(1_000_000));
	}

	@Test
	void everyPathChecksProjectRequestAndOffer() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 900_000);
		AppUser stranger = completedUser("외부인");
		Long strangerProject = createProject(stranger);

		for (AppUser outsider : List.of(stranger, partnerA)) {
			for (MockHttpServletRequestBuilder request : paths(projectId, requestId, offerA, offerB)) {
				assertThat(mockMvc.perform(bearer(request, outsider).with(csrf())).andReturn().getResponse().getStatus())
					.isEqualTo(403);
			}
		}
		// 자기 프로젝트 경로에 남의 요청 ID를 넣어도 닿지 않는다.
		for (MockHttpServletRequestBuilder request : paths(strangerProject, requestId, offerA, offerB)) {
			mockMvc.perform(bearer(request, stranger).with(csrf())).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error.code").value("QUOTE_404"));
		}
		for (MockHttpServletRequestBuilder request : paths(projectId, requestId, offerA, offerB)) {
			mockMvc.perform(request.with(csrf())).andExpect(status().isUnauthorized());
		}
		assertThat(count("SELECT COUNT(*) FROM quote_offer_favorite")).isZero();
	}

	private List<MockHttpServletRequestBuilder> paths(Long project, long requestId, long offerA, long offerB) {
		String base = offers(project, requestId);
		return List.of(get(base), get(base + "/" + offerA), get(base + "/compare?offerIds=" + offerA + "," + offerB),
			put(base + "/" + offerA + "/favorite"), delete(base + "/" + offerA + "/favorite"));
	}
}
