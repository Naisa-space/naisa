package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 업체가 받은 매칭 */
class PartnerMatchIntegrationTest extends MatchTestSupport {

	@Test
	void companyReadsOnlyItsMatchesWithoutPersonalInfo() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerA);

		String list = read(partnerA, "/api/partner/matches?state=PENDING&state=CONFIRMED").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(matchId))
			.andExpect(jsonPath("$.data.content[0].fromRegion").value("SEOUL"))
			.andExpect(jsonPath("$.data.content[0].totalWon").value(1_000_000))
			.andReturn().getResponse().getContentAsString();
		String detail = read(partnerA, PARTNER_MATCHES + matchId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.actions[0]").value("ACCEPT"))
			.andExpect(jsonPath("$.data.actions[1]").value("REJECT"))
			.andExpect(jsonPath("$.data.projectId").isEmpty())
			.andExpect(jsonPath("$.data.move.memo").value("피아노 있음"))
			.andReturn().getResponse().getContentAsString();
		assertThat(list + detail).doesNotContain("비밀", "1201호", "06236", "소유자", "@example.com");

		read(partnerA, "/api/partner/matches?state=CONFIRMED").andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, "/api/partner/matches").andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, PARTNER_MATCHES + matchId).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MATCH_404"));
		read(owner, "/api/partner/matches").andExpect(status().isForbidden());
		read(partnerA, "/api/partner/matches?state=UNKNOWN").andExpect(status().isBadRequest());
		setCompany(partnerA, "service_status", "SUSPENDED");
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
	}

	@Test
	void companyAcceptsOnceAndOnlyItsOwn() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		act(partnerB, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isNotFound());
		for (int i = 0; i < 2; i++) {
			act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("CONFIRMED"))
				.andExpect(jsonPath("$.data.confirmedAt").isNotEmpty());
		}
		act(partnerA, PARTNER_MATCHES + matchId + "/reject").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_STATE_409"));
		assertThat(count("SELECT COUNT(*) FROM moving_match_event WHERE match_id = ?", matchId)).isEqualTo(2);
	}

	/** 거절하면 이유가 요청자에게 보이고, 요청자는 남은 견적에서 다시 고를 수 있다. */
	@Test
	void rejectionReleasesTheRequest() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerA);
		for (int i = 0; i < 2; i++) {
			act(partnerA, PARTNER_MATCHES + matchId + "/reject").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.state").value("REJECTED"));
		}
		read(owner, matches(projectId) + matchId).andExpect(jsonPath("$.data.closeReason").value("REJECTED"))
			.andExpect(jsonPath("$.data.rejectReason").value("일정이 바뀌었습니다"));
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isConflict());
		select(requestId, offerA).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		select(requestId, offerB).andExpect(status().isOk());
	}

	/** 확정하면 요청·선택 견적·나머지 견적이 함께 바뀌고 나머지 견적의 내용과 이력은 남는다. */
	@Test
	void confirmationClosesRemainingOffers() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		act(partnerA, PARTNER_MATCHES + selected(requestId, offerA) + "/accept").andExpect(status().isOk());

		String base = "/api/projects/" + projectId + "/quote-requests/" + requestId;
		read(owner, base + "/offers").andExpect(jsonPath("$.data.requestStatus").value("MATCHED"))
			.andExpect(jsonPath("$.data.offers[0].id").value(offerA))
			.andExpect(jsonPath("$.data.offers[0].state").value("MATCHED"))
			.andExpect(jsonPath("$.data.offers[1].state").value("CLOSED"))
			.andExpect(jsonPath("$.data.offers[1].totalWon").value(900_000))
			.andExpect(jsonPath("$.data.stateCounts.closed").value(1));
		read(partnerB, OFFERS + "/" + offerB + "/revisions").andExpect(jsonPath("$.data.length()").value(1));
		read(partnerB, OFFERS + "?state=CLOSED").andExpect(jsonPath("$.data.totalElements").value(1));
		read(partnerA, OFFERS + "?state=VALID").andExpect(jsonPath("$.data.totalElements").value(0));

		// 확정 뒤에는 어느 견적도 바꾸거나 철회할 수 없고, 선택되지 않은 업체는 현장 정보를 더 볼 수 없다.
		for (AppUser partner : new AppUser[] {partnerA, partnerB}) {
			long offerId = partner == partnerA ? offerA : offerB;
			update(partner, offerId, 1, offerBody(500_000)).andExpect(jsonPath("$.error.code").value("OFFER_STATE_409"));
			withdraw(partner, offerId).andExpect(jsonPath("$.error.code").value("OFFER_STATE_409"));
		}
		read(partnerB, REQUESTS + "/" + requestId + "/layout").andExpect(status().isNotFound());
		read(partnerA, REQUESTS + "/" + requestId + "/layout").andExpect(status().isOk());
		act(owner, base + "/cancel").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("QUOTE_STATE_409"));
		select(requestId, offerB).andExpect(jsonPath("$.error.code").value("MATCH_ACTIVE_409"));
	}

	@Test
	void companyStartsThenCompletes() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		String path = PARTNER_MATCHES + matchId;
		act(partnerA, path + "/complete").andExpect(status().isConflict());
		act(partnerB, path + "/start").andExpect(status().isNotFound());
		for (int i = 0; i < 2; i++) {
			act(partnerA, path + "/start").andExpect(status().isOk()).andExpect(jsonPath("$.data.state").value("IN_PROGRESS"));
		}
		// 시작한 이사는 어느 쪽도 취소할 수 없다.
		act(partnerA, path + "/cancel-request").andExpect(status().isConflict());
		act(owner, matches(projectId) + matchId + "/cancel-request").andExpect(status().isConflict());
		for (int i = 0; i < 2; i++) {
			act(partnerA, path + "/complete").andExpect(status().isOk()).andExpect(jsonPath("$.data.state").value("COMPLETED"))
				.andExpect(jsonPath("$.data.completedAt").isNotEmpty());
		}
		read(owner, matches(projectId) + matchId).andExpect(jsonPath("$.data.state").value("COMPLETED"))
			.andExpect(jsonPath("$.data.actions.length()").value(0));
		assertThat(requestStatus(requestId)).isEqualTo("MATCHED");
	}

	/** 취소 답을 기다리는 동안에는 이사를 시작할 수 없다. */
	@Test
	void cannotStartWhileCancelIsPending() throws Exception {
		long matchId = confirmed(publishedRequest());
		act(owner, matches(projectId) + matchId + "/cancel-request").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + matchId + "/start").andExpect(status().isConflict());
		assertThat(stateOf(matchId)).isEqualTo("CANCEL_PENDING");
	}
}
