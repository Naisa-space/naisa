package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 16단계 회귀: 두 업체의 제출·수정·철회가 서로 섞이지 않고, 정지·취소가 겹쳐도 규칙이 지켜지는지 본다. */
class PartnerOfferFlowTest extends PartnerQuoteTestSupport {

	@Test
	void twoCompaniesQuoteWithoutSeeingEachOther() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 811_000);
		long offerB = submitted(partnerB, requestId, 622_000);
		update(partnerA, offerA, 1, offerBody(733_000)).andExpect(status().isOk());
		withdraw(partnerB, offerB).andExpect(status().isOk());

		StringBuilder seenByA = new StringBuilder();
		for (String path : List.of(REQUESTS, REQUESTS + "/" + requestId, OFFERS, OFFERS + "/" + offerA,
			OFFERS + "/" + offerA + "/revisions")) {
			seenByA.append(read(partnerA, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
		}
		assertThat(seenByA).contains("933000").doesNotContain("622000", "822000", "나이사");
		assertOtherCompanyBlocked(partnerA, offerB);
		assertOtherCompanyBlocked(partnerB, offerA);
		assertThat(count("SELECT COUNT(*) FROM quote_offer_revision WHERE offer_id = ?", offerA)).isEqualTo(2);
		assertThat(jdbcTemplate.queryForObject("SELECT total_won FROM quote_offer WHERE id = ?", Long.class, offerA))
			.isEqualTo(933_000);
	}

	/** 정지 전에 발급한 토큰으로도 모든 업체 견적 기능이 닫히고, 해제하면 다시 열린다. */
	@Test
	void suspendedCompanyLosesEveryQuoteFeature() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		setCompany(partnerA, "service_status", "SUSPENDED");
		for (String path : List.of(REQUESTS, REQUESTS + "/" + requestId, REQUESTS + "/" + requestId + "/inventory",
			REQUESTS + "/" + requestId + "/layout", OFFERS, OFFERS + "/" + offerId, OFFERS + "/" + offerId + "/revisions")) {
			read(partnerA, path).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
		}
		update(partnerA, offerId, 1, offerBody(1)).andExpect(status().isForbidden());
		withdraw(partnerA, offerId).andExpect(status().isForbidden());
		setCompany(partnerA, "service_status", "ACTIVE");
		read(partnerA, OFFERS + "/" + offerId).andExpect(status().isOk());
	}

	@Test
	void unapprovedCompanyAndAnonymousAreRejected() throws Exception {
		long requestId = publishedRequest();
		setCompany(partnerA, "approval_status", "PENDING");
		submit(partnerA, requestId, UUID.randomUUID().toString(), offerBody(1)).andExpect(status().isForbidden());
		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(REQUESTS))
			.andExpect(status().isUnauthorized());
	}

	/** 취소와 제출이 겹치면 취소 전 제출만 남는다. 취소된 뒤에는 어떤 견적도 새로 생기지 않는다. */
	@Test
	void cancelAndSubmitAtTheSameTimeStayConsistent() throws Exception {
		long requestId = publishedRequest();
		List<AppUser> partners = List.of(partnerA, partnerB);
		List<Integer> statuses = PartnerOfferIntegrationTest.together(3, i -> i == 2
			? mockMvc.perform(bearer(post("/api/projects/" + projectId + "/quote-requests/" + requestId + "/cancel"), owner)
				.with(csrf()))
			: submit(partners.get(i), requestId, UUID.randomUUID().toString(), offerBody(800_000)));
		assertThat(statuses).containsAnyOf(200).isSubsetOf(200, 409);
		long accepted = statuses.subList(0, 2).stream().filter(code -> code == 200).count();
		assertThat(count("SELECT COUNT(*) FROM quote_offer")).isEqualTo((int) accepted);
		assertThat(count("""
			SELECT COUNT(*) FROM quote_offer o JOIN quote_request r ON r.id = o.request_id
			WHERE o.submitted_at > r.cancelled_at""")).isZero();
		AppUser late = partner("늦은업체", List.of("SEOUL"), List.of());
		submit(late, requestId, UUID.randomUUID().toString(), offerBody(1)).andExpect(status().isConflict());
	}

	void assertOtherCompanyBlocked(AppUser user, long offerId) throws Exception {
		read(user, OFFERS + "/" + offerId).andExpect(status().isNotFound());
		read(user, OFFERS + "/" + offerId + "/revisions").andExpect(status().isNotFound());
		update(user, offerId, 1, offerBody(1)).andExpect(status().isNotFound());
		withdraw(user, offerId).andExpect(status().isNotFound());
	}
}
