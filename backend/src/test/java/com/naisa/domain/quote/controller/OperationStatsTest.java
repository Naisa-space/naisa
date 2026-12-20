package com.naisa.domain.quote.controller;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;

/** 관리자 운영 통계 */
class OperationStatsTest extends AdminOperationTestSupport {

	static final String STATS = "/api/admin/operation-stats";

	@Test
	void countsEventsPerCompanyAndInTotal() throws Exception {
		completedWith(partnerA);
		long cancelled = confirmed(publishedRequest());
		act(owner, matches(projectId) + cancelled + "/cancel-request").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + cancelled + "/cancel-request/accept").andExpect(status().isOk());
		long handled = reported(owner, companyReport(partnerA));
		handle(admin, handled, "RESOLVED", "경고").andExpect(status().isOk());
		reported(owner, companyReport(partnerB));

		read(admin, STATS).andExpect(status().isOk()).andExpect(jsonPath("$.data.to").value(today().toString()))
			.andExpect(jsonPath("$.data.from").value(today().minusDays(29).toString()))
			.andExpect(jsonPath("$.data.counts.requestsPublished").value(2))
			.andExpect(jsonPath("$.data.counts.offersSubmitted").value(2))
			.andExpect(jsonPath("$.data.counts.matchesConfirmed").value(2))
			.andExpect(jsonPath("$.data.counts.matchesCompleted").value(1))
			.andExpect(jsonPath("$.data.counts.matchesCancelled").value(1))
			.andExpect(jsonPath("$.data.counts.reportsReceived").value(2))
			.andExpect(jsonPath("$.data.counts.reportsHandled").value(1))
			.andExpect(jsonPath("$.data.openReports").value(1));
		read(admin, STATS + "/companies").andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].companyName").value("가이사"))
			.andExpect(jsonPath("$.data.content[0].offersSubmitted").value(2))
			.andExpect(jsonPath("$.data.content[0].matchesConfirmed").value(2))
			.andExpect(jsonPath("$.data.content[0].matchesCompleted").value(1))
			.andExpect(jsonPath("$.data.content[0].matchesCancelled").value(1))
			.andExpect(jsonPath("$.data.content[0].reportsReceived").value(1))
			.andExpect(jsonPath("$.data.content[0].reportsHandled").value(1))
			.andExpect(jsonPath("$.data.content[1].offersSubmitted").value(0))
			.andExpect(jsonPath("$.data.content[1].reportsReceived").value(1))
			.andExpect(jsonPath("$.data.content[1].reportsHandled").value(0));
		expectTotal(STATS + "/companies?q=나이사", 1);
	}

	/** 사건마다 한국 날짜 경계에서 통계와 목록이 같은 수를 낸다. */
	@Test
	void periodBoundaryMatchesLists() throws Exception {
		Completed done = completedWith(partnerA);
		long cancelled = confirmed(publishedRequest());
		act(owner, matches(projectId) + cancelled + "/cancel-request").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + cancelled + "/cancel-request/accept").andExpect(status().isOk());
		long reportId = reported(owner, companyReport(partnerA));
		handle(admin, reportId, "DISMISSED", "문제 없음").andExpect(status().isOk());
		long requestId = jdbcTemplate.queryForObject("SELECT request_id FROM moving_match WHERE id = ?", Long.class, done.matchId());
		long offerId = jdbcTemplate.queryForObject("SELECT offer_id FROM moving_match WHERE id = ?", Long.class, done.matchId());

		String period = "from=2026-03-01&to=2026-03-31";
		for (var bound : Map.of("2026-02-28T14:59:59.999", 0, "2026-02-28T15:00:00", 1, "2026-03-31T14:59:59.999", 1,
			"2026-03-31T15:00:00", 0).entrySet()) {
			String time = bound.getKey();
			setTime("quote_request", "published_at", requestId, time);
			setTime("quote_offer", "submitted_at", offerId, time);
			setTime("moving_match", "confirmed_at", done.matchId(), time);
			setTime("moving_match", "completed_at", done.matchId(), time);
			setTime("moving_match", "closed_at", cancelled, time);
			setTime("service_report", "created_at", reportId, time);
			setTime("service_report", "handled_at", reportId, time);
			int expected = bound.getValue();
			var overview = read(admin, STATS + "?" + period).andExpect(status().isOk());
			for (String name : new String[] { "requestsPublished", "offersSubmitted", "matchesConfirmed", "matchesCompleted",
				"matchesCancelled", "reportsReceived", "reportsHandled" }) {
				overview.andExpect(jsonPath("$.data.counts." + name).value(expected));
			}
			var company = read(admin, STATS + "/companies?" + period);
			for (String name : new String[] { "offersSubmitted", "matchesConfirmed", "matchesCompleted", "matchesCancelled",
				"reportsReceived", "reportsHandled" }) {
				company.andExpect(jsonPath("$.data.content[0]." + name).value(expected));
			}
			String ofCompany = "&companyId=" + companyId(partnerA);
			expectTotal("/api/admin/quote-requests?" + period, expected);
			expectTotal("/api/admin/quote-offers?" + period + ofCompany, expected);
			for (String basis : new String[] { "CONFIRMED", "COMPLETED", "CANCELLED" }) {
				expectTotal("/api/admin/matches?basis=" + basis + "&" + period + ofCompany, expected);
			}
			for (String basis : new String[] { "RECEIVED", "HANDLED" }) {
				expectTotal(REPORTS + "?basis=" + basis + "&targetType=COMPANY&targetId=" + companyId(partnerA) + "&" + period, expected);
			}
		}
	}

	@Test
	void invalidPeriodsAreRejected() throws Exception {
		read(admin, STATS + "?from=2026-03-02&to=2026-03-01").andExpect(status().isBadRequest());
		read(admin, STATS + "?from=2025-01-01&to=2026-01-01").andExpect(status().isOk());
		read(admin, STATS + "?from=2025-01-01&to=2026-01-02").andExpect(status().isBadRequest());
		read(admin, STATS + "/companies?from=2026-13-01").andExpect(status().isBadRequest());
	}
}
