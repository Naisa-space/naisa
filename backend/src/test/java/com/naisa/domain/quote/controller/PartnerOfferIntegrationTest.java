package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** 16단계 업체 견적 제출·변경. 실제 HTTP·JWT·업체 상태를 거친다. */
class PartnerOfferIntegrationTest extends PartnerQuoteTestSupport {

	@Test
	void submitStoresEveryPartAndLeavesNewRequestList() throws Exception {
		long requestId = publishedRequest();
		submit(partnerA, requestId, key(), offerBody(800_000)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("VALID"))
			.andExpect(jsonPath("$.data.request.status").value("OPEN"))
			.andExpect(jsonPath("$.data.revision").value(1))
			.andExpect(jsonPath("$.data.totalWon").value(1_000_000))
			.andExpect(jsonPath("$.data.details[0].name").value("포장"))
			.andExpect(jsonPath("$.data.fixedExtras[0].amountWon").value(50_000))
			.andExpect(jsonPath("$.data.conditionalExtras[0].condition").value("엘리베이터 사용 불가 시"))
			.andExpect(jsonPath("$.data.includedServices[0]").value("CLEANING"))
			.andExpect(jsonPath("$.data.transport.vehicleSize").value("TON_5"))
			.andExpect(jsonPath("$.data.transport.crewCount").value(3))
			.andExpect(jsonPath("$.data.validUntilDate").value(today().plusDays(5).toString()));
		read(partnerA, REQUESTS).andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, REQUESTS).andExpect(jsonPath("$.data.totalElements").value(1));
		read(partnerA, REQUESTS + "/" + requestId).andExpect(jsonPath("$.data.myOffer.state").value("VALID"));
		read(partnerB, REQUESTS + "/" + requestId).andExpect(jsonPath("$.data.myOffer").doesNotExist());
	}

	@Test
	void submitRejectsWrongTotalsAndInvalidInput() throws Exception {
		long id = publishedRequest();
		submit(partnerA, id, key(), offerBody(800_000, 800_000, today().plusDays(5))).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("OFFER_TOTAL_400"));
		submit(partnerA, id, key(), offerBody(800_000, 1_000_000, today().plusDays(11))).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("OFFER_VALIDITY_400"));
		submit(partnerA, id, key(), offerBody(800_000, 1_000_000, today().minusDays(1))).andExpect(status().isBadRequest());
		for (String bad : List.of(offerBody(800_000).replace("TON_5", "TON_99"), offerBody(800_000).replace("CLEANING", "HOME"),
			offerBody(800_000).replace("엘리베이터 사용 불가 시", " "), offerBody(800_000).replace("\"crewCount\":3", "\"crewCount\":0"),
			offerBody(-1), "{}")) {
			submit(partnerA, id, key(), bad).andExpect(status().isBadRequest());
		}
		submit(partnerA, id, "not-uuid", offerBody(800_000)).andExpect(status().isBadRequest());
		assertThat(count("SELECT COUNT(*) FROM quote_offer")).isZero();
	}

	@Test
	void submitRequiresOpenRequestAndEligibleOperableCompany() throws Exception {
		long id = publishedRequest();
		submit(partner("제주", List.of("JEJU"), List.of()), id, key(), offerBody(1)).andExpect(status().isNotFound());
		submit(owner, id, key(), offerBody(1)).andExpect(status().isForbidden());
		setCompany(partnerB, "service_status", "SUSPENDED");
		submit(partnerB, id, key(), offerBody(1)).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
		submitted(partnerA, id, 800_000);
		submit(partnerA, id, key(), offerBody(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_DUPLICATE_409"));
		setCompany(partnerB, "service_status", "ACTIVE");
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", id);
		submit(partnerB, id, key(), offerBody(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_CLOSED_409"));
	}

	static String key() {
		return UUID.randomUUID().toString();
	}
}
