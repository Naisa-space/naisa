package com.naisa.domain.quote.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.naisa.domain.user.domain.AppUser;

/** 업체 신청부터 견적·매칭까지 한 토큰으로 이어서, 승인·정지가 견적 기능에 바로 반영되는지 본다. */
class PartnerApprovalFlowTest extends AdminOperationTestSupport {

	private static final String APPLICATION = "/api/partner-applications/me";
	private static final byte[] PDF = "%PDF-1.7\n증빙\n%%EOF".getBytes(StandardCharsets.UTF_8);

	@Test
	void approvedApplicantQuotesWithTheTokenIssuedBefore() throws Exception {
		long requestId = publishedRequest();
		AppUser applicant = completedUser("새업체");
		String token = tokenService.issue(applicant.getId()).accessToken();
		as(token, post(APPLICATION), "{\"companyName\":\"새이사\"}").andExpect(status().isOk());
		as(token, put(APPLICATION), """
			{"name":"새이사","businessNumber":"124-81-00998","representativeName":"김대표","phone":"010-1234-5678",
			 "businessAddress":"서울시 강남구 1"}""").andExpect(status().isOk());
		mockMvc.perform(with(token, post(APPLICATION + "/documents")).with(csrf()).param("type", "BUSINESS_REGISTRATION")
			.param("fileName", "등록증.pdf").contentType(MediaType.APPLICATION_OCTET_STREAM).content(PDF))
			.andExpect(status().isOk());
		Long companyId = companyId(applicant);
		String review = "/api/admin/partner-applications/" + companyId;

		as(token, post(APPLICATION + "/submit"), "{}").andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		blocked(token, "AUTH_PARTNER_403");
		mockMvc.perform(json(post(review + "/reject"), admin, "{\"reason\":\"등록증이 흐립니다\"}")).andExpect(status().isOk());
		mockMvc.perform(with(token, get(APPLICATION))).andExpect(jsonPath("$.data.approvalStatus").value("REJECTED"))
			.andExpect(jsonPath("$.data.rejectionReason").value("등록증이 흐립니다"));
		blocked(token, "AUTH_PARTNER_403");
		as(token, post(APPLICATION + "/submit"), "{}").andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		mockMvc.perform(json(post(review + "/approve"), admin, "{}")).andExpect(status().isOk());
		mockMvc.perform(with(token, get("/api/users/me"))).andExpect(jsonPath("$.data.role").value("PARTNER"));

		as(token, put("/api/partner/me/regions"), "{\"regions\":[\"SEOUL\"]}").andExpect(status().isOk());
		mockMvc.perform(with(token, get(REQUESTS))).andExpect(jsonPath("$.data.content[0].id").value(requestId));
		as(token, post(REQUESTS + "/" + requestId + "/offers"),
			"{\"submitKey\":\"" + PartnerOfferIntegrationTest.key() + "\",\"offer\":" + offerBody(800_000) + "}")
			.andExpect(status().isOk());
		read(owner, "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers")
			.andExpect(jsonPath("$.data.offers[0].company.name").value("새이사"));
	}

	/** 정지 전에 발급한 토큰이라도 답·열람이 막히고 새로 선택되지 않는다. 해제하면 멈춘 자리에서 이어진다. */
	@Test
	void suspensionStopsAnOngoingMatchUntilResumed() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		String token = tokenService.issue(partnerA.getId()).accessToken();
		serviceStatus("{\"status\":\"SUSPENDED\",\"reason\":\"민원 확인 중\"}");
		blocked(token, "PARTNER_SUSPENDED");
		as(token, post(PARTNER_MATCHES + matchId + "/accept"), "{}").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
		mockMvc.perform(with(token, get("/api/partner/me"))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.serviceStatusReason").value("민원 확인 중"));
		act(owner, matches(projectId) + matchId + "/cancel-selection").andExpect(status().isOk());
		select(requestId, offerId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));

		serviceStatus("{\"status\":\"ACTIVE\"}");
		long again = selected(requestId, offerId);
		as(token, post(PARTNER_MATCHES + again + "/accept"), "{}").andExpect(jsonPath("$.data.state").value("CONFIRMED"));
	}

	private void serviceStatus(String body) throws Exception {
		mockMvc.perform(json(patch("/api/admin/partners/" + companyId(partnerA) + "/service-status"), admin, body))
			.andExpect(status().isOk());
	}

	private void blocked(String token, String code) throws Exception {
		for (String path : List.of(REQUESTS, OFFERS, "/api/partner/matches", "/api/partner/reviews")) {
			mockMvc.perform(with(token, get(path))).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.code").value(code));
		}
	}

	private ResultActions as(String token, MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(with(token, request).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static MockHttpServletRequestBuilder with(String token, MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}
}
