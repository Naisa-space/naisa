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

	@Test
	void updateReplacesContentAndKeepsEveryRevision() throws Exception {
		long offerId = submitted(partnerA, publishedRequest(), 800_000);
		String cheaper = offerBody(700_000).replace("\"includedServices\":[\"FULL_PACKING\",\"CLEANING\"]", "\"includedServices\":[]");
		update(partnerA, offerId, 1, cheaper).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.revision").value(2))
			.andExpect(jsonPath("$.data.totalWon").value(900_000))
			.andExpect(jsonPath("$.data.includedServices.length()").value(0))
			.andExpect(jsonPath("$.data.editable").value(true));
		// 같은 내용을 다시 보내면 이력이 늘지 않는다(응답을 못 받은 재시도는 예전 revision으로 온다).
		update(partnerA, offerId, 1, cheaper).andExpect(status().isOk()).andExpect(jsonPath("$.data.revision").value(2));
		update(partnerA, offerId, 1, offerBody(600_000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_REVISION_409"));
		update(partnerA, offerId, 2, offerBody(600_000, 1, today())).andExpect(status().isBadRequest());
		read(partnerA, OFFERS + "/" + offerId + "/revisions").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].changeType").value("UPDATED"))
			.andExpect(jsonPath("$.data[1].changeType").value("SUBMITTED"))
			.andExpect(jsonPath("$.data[1].content.price.baseWon").value(800_000))
			.andExpect(jsonPath("$.data[1].content.terms.includedServices.length()").value(2));
	}

	@Test
	void updateIsAllowedOnlyWhileRequestIsOpen() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		// 유효기간이 지난 견적도 모집 중이면 새 기간으로 살릴 수 있다.
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", offerId);
		update(partnerA, offerId, 1, offerBody(800_000)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("VALID"));
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", requestId);
		update(partnerA, offerId, 2, offerBody(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_CLOSED_409"));
		update(partnerB, offerId, 2, offerBody(1)).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("OFFER_404"));
	}

	@Test
	void withdrawIsFinalAndIdempotent() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		// 모집이 끝난 뒤에도 철회할 수 있다.
		jdbcTemplate.update("UPDATE quote_request SET status = 'CLOSED' WHERE id = ?", requestId);
		withdraw(partnerB, offerId).andExpect(status().isNotFound());
		for (int i = 0; i < 2; i++) {
			withdraw(partnerA, offerId).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("WITHDRAWN"))
				.andExpect(jsonPath("$.data.revision").value(2))
				.andExpect(jsonPath("$.data.withdrawable").value(false))
				.andExpect(jsonPath("$.data.withdrawReason").value("일정이 찼습니다"));
		}
		jdbcTemplate.update("UPDATE quote_request SET status = 'OPEN' WHERE id = ?", requestId);
		update(partnerA, offerId, 2, offerBody(1)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("OFFER_STATE_409"));
		submit(partnerA, requestId, key(), offerBody(1)).andExpect(status().isConflict());
		read(partnerA, OFFERS + "/" + offerId + "/revisions").andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].changeType").value("WITHDRAWN"));
	}

	@Test
	void cancelledRequestLocksItsOffers() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		jdbcTemplate.update("UPDATE quote_request SET status = 'CANCELLED' WHERE id = ?", requestId);
		withdraw(partnerA, offerId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("QUOTE_STATE_409"));
		update(partnerA, offerId, 1, offerBody(1)).andExpect(status().isConflict());
	}

	@Test
	void listAndDetailShowOwnOffersByState() throws Exception {
		long valid = submitted(partnerB, publishedRequest(), 800_000);
		long expired = submitted(partnerB, publishedRequest(createProject(owner), "BUSAN", "OFFICE", 10), 500_000);
		long withdrawn = submitted(partnerB, publishedRequest(createProject(owner), "SEOUL", HOME, 10), 400_000);
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", expired);
		withdraw(partnerB, withdrawn);

		read(partnerB, OFFERS).andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.content[0].id").value(withdrawn));
		assertState("VALID", valid);
		assertState("EXPIRED", expired);
		assertState("WITHDRAWN", withdrawn);
		read(partnerB, OFFERS + "?state=RECEIVED").andExpect(status().isBadRequest());
		read(partnerB, OFFERS + "/" + valid).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.request.moveType").value(HOME))
			.andExpect(jsonPath("$.data.totalWon").value(1_000_000));
		read(partnerA, OFFERS).andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerA, OFFERS + "/" + valid).andExpect(status().isNotFound());
	}

	void assertState(String state, long id) throws Exception {
		read(partnerB, OFFERS + "?state=" + state).andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(id))
			.andExpect(jsonPath("$.data.content[0].state").value(state));
	}

	@Test
	void retryWithSameKeyReturnsFirstOfferEvenAfterDeadline() throws Exception {
		long requestId = publishedRequest();
		String key = key();
		long offerId = data(submit(partnerA, requestId, key, offerBody(800_000))).get("id").asLong();
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", requestId);
		submit(partnerA, requestId, key.toUpperCase(), offerBody(800_000)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(offerId)).andExpect(jsonPath("$.data.revision").value(1));
		assertThat(count("SELECT COUNT(*) FROM quote_offer_revision")).isEqualTo(1);
	}

	@Test
	void concurrentSubmitsKeepOneOffer() throws Exception {
		long requestId = publishedRequest();
		List<Integer> statuses = together(6, i -> submit(partnerA, requestId, key(), offerBody(800_000 + i)));
		assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
		assertThat(count("SELECT COUNT(*) FROM quote_offer")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM quote_offer_revision")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM quote_offer_cost")).isEqualTo(3);

		String sameKey = key();
		assertThat(together(6, i -> submit(partnerB, requestId, sameKey, offerBody(800_000)))).containsOnly(200);
		assertThat(count("SELECT COUNT(*) FROM quote_offer")).isEqualTo(2);
	}

	/** 업체 행 잠금을 거치지 않아도 DB가 같은 업체의 두 번째 견적을 막는다. */
	@Test
	void databaseRejectsSecondOfferOfSameCompany() throws Exception {
		submitted(partnerA, publishedRequest(), 800_000);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcTemplate.update("""
			INSERT INTO quote_offer (request_id, company_id, submit_key, base_won, total_won, vehicle_size, vehicle_count,
			  crew_count, valid_until, submitted_by, submitted_at, updated_at)
			SELECT request_id, company_id, ?, base_won, total_won, vehicle_size, vehicle_count, crew_count, valid_until,
			  submitted_by, submitted_at, updated_at FROM quote_offer""", key()))
			.isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
	}

	interface Call {
		org.springframework.test.web.servlet.ResultActions run(int index) throws Exception;
	}

	/** 같은 순간에 시작하도록 맞춰 보내고 상태 코드를 모은다. */
	static List<Integer> together(int threads, Call call) throws Exception {
		var start = new java.util.concurrent.CountDownLatch(1);
		try (var pool = java.util.concurrent.Executors.newFixedThreadPool(threads)) {
			var futures = java.util.stream.IntStream.range(0, threads).mapToObj(i -> pool.submit(() -> {
				start.await();
				return call.run(i).andReturn().getResponse().getStatus();
			})).toList();
			start.countDown();
			List<Integer> statuses = new java.util.ArrayList<>();
			for (var future : futures) statuses.add(future.get(30, java.util.concurrent.TimeUnit.SECONDS));
			return statuses;
		}
	}

	static String key() {
		return UUID.randomUUID().toString();
	}
}
