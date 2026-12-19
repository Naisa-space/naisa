package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.service.MoveReminderScheduler;
import com.naisa.domain.quote.service.MoveReminderService;
import com.naisa.domain.quote.service.OfferExpiryService;
import com.naisa.domain.quote.service.QuoteRequestService;
import com.naisa.domain.user.domain.AppUser;

/** 견적·매칭 사건이 누구에게 어떤 화면으로 가는 알림을 남기는지 */
class QuoteNotificationTest extends MatchTestSupport {

	@Autowired OfferExpiryService offerExpiryService;
	@Autowired QuoteRequestService quoteRequestService;
	@Autowired MoveReminderScheduler reminderScheduler;
	@Autowired MoveReminderService reminderService;
	@Autowired MovingMatchRepository matchRepository;

	@Test
	void publishedRequestReachesEligibleCompaniesOnce() throws Exception {
		AppUser jeju = partner("제주이사", List.of("JEJU"), List.of());
		AppUser closed = partner("휴업이사", List.of("SEOUL"), List.of());
		AppUser suspended = partner("정지이사", List.of("SEOUL"), List.of());
		setCompany(closed, "business_status", "PAUSED");
		setCompany(suspended, "service_status", "SUSPENDED");
		long requestId = publishedRequest();
		mockMvc.perform(bearer(post("/api/projects/" + projectId + "/quote-requests/" + requestId + "/publish"), owner)
			.with(csrf())).andExpect(status().isOk());
		for (AppUser company : List.of(partnerA, partnerB)) {
			Map<String, Object> row = only(company, "QUOTE_REQUEST_RECEIVED");
			assertThat(row).containsEntry("SCREEN", "PARTNER_REQUEST").containsEntry("REQUEST_ID", requestId)
				.containsEntry("PROJECT_ID", null);
			assertThat(row.get("BODY").toString()).startsWith("서울특별시 → 경기도").doesNotContain("비밀로", "1201호");
		}
		for (AppUser other : List.of(jeju, closed, suspended, owner)) assertThat(typesOf(other)).isEmpty();
	}

	@Test
	void submittedOfferReachesTheProjectOwnerOnce() throws Exception {
		AppUser editor = member("편집자", "EDITOR");
		long requestId = publishedRequest();
		String key = PartnerOfferIntegrationTest.key();
		for (int i = 0; i < 2; i++) submit(partnerA, requestId, key, offerBody(800_000)).andExpect(status().isOk());
		Map<String, Object> row = only(owner, "OFFER_RECEIVED");
		assertThat(row).containsEntry("SCREEN", "OFFER").containsEntry("PROJECT_ID", projectId)
			.containsEntry("REQUEST_ID", requestId).containsEntry("BODY", "가이사의 견적 1,000,000원");
		assertThat(typesOf(editor)).isEmpty();
		submitted(partnerB, requestId, 700_000);
		assertThat(typesOf(owner)).containsExactly("OFFER_RECEIVED", "OFFER_RECEIVED");
	}

	@Test
	void selectionReachesOnlyTheChosenCompany() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		String key = PartnerOfferIntegrationTest.key();
		for (int i = 0; i < 2; i++) select(owner, projectId, requestId, offerId, 1, key).andExpect(status().isOk());
		Map<String, Object> row = only(partnerA, "MATCH_REQUESTED");
		assertThat(row).containsEntry("SCREEN", "PARTNER_MATCH").containsEntry("PROJECT_ID", null);
		assertThat(row.get("MATCH_ID")).isNotNull();
		assertThat(row.get("BODY").toString()).doesNotContain("이사고객", "01099998888");
		assertThat(typesOf(partnerB)).containsExactly("QUOTE_REQUEST_RECEIVED");
	}

	@Test
	void matchChangesReachTheCounterpart() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerB);
		act(partnerB, PARTNER_MATCHES + matchId + "/reject").andExpect(status().isOk());
		only(owner, "MATCH_REJECTED");
		act(owner, matches(projectId) + selected(requestId, offerA) + "/cancel-selection").andExpect(status().isOk());
		assertThat(only(partnerA, "MATCH_CANCELLED").get("BODY").toString()).contains("요청자가 선택을 취소");
		matchId = selected(requestId, offerA);
		clear();
		String own = matches(projectId) + matchId;
		String partner = PARTNER_MATCHES + matchId;
		act(partnerA, partner + "/accept").andExpect(status().isOk());
		act(partnerA, partner + "/accept").andExpect(status().isOk());
		assertThat(only(owner, "MATCH_ACCEPTED")).containsEntry("SCREEN", "MATCH").containsEntry("PROJECT_ID", projectId)
			.containsEntry("MATCH_ID", matchId);
		act(owner, own + "/cancel-request").andExpect(status().isOk());
		assertThat(only(partnerA, "MATCH_CANCEL_REQUESTED").get("BODY").toString()).doesNotContain("일정이 바뀌었습니다");
		act(partnerA, partner + "/cancel-request/reject").andExpect(status().isOk());
		act(partnerA, partner + "/start").andExpect(status().isOk());
		act(partnerA, partner + "/complete").andExpect(status().isOk());
		assertThat(typesOf(owner)).containsExactly("MATCH_ACCEPTED", "MATCH_CANCEL_REJECTED", "MATCH_STARTED",
			"MATCH_COMPLETED");
		assertThat(typesOf(partnerA)).containsExactly("MATCH_CANCEL_REQUESTED");
		assertThat(typesOf(partnerB)).isEmpty();
	}

	@Test
	void agreedCancelAndAutomaticEndsAreNotified() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request").andExpect(status().isOk());
		clear();
		act(owner, matches(projectId) + matchId + "/cancel-request/accept").andExpect(status().isOk());
		assertThat(typesOf(partnerA)).containsExactly("MATCH_CANCELLED");
		assertThat(typesOf(owner)).isEmpty();

		Long other = createProject(owner);
		long second = publishedRequest(other, "SEOUL", HOME, 10);
		long offerId = submitted(partnerA, second, 800_000);
		clear();
		select(owner, other, second, offerId, 1, PartnerOfferIntegrationTest.key()).andExpect(status().isOk());
		withdraw(partnerA, offerId).andExpect(status().isOk());
		assertThat(only(owner, "MATCH_CANCELLED").get("BODY").toString()).contains("업체가 견적을 철회");
		long offerB = submitted(partnerB, second, 700_000);
		select(owner, other, second, offerB, 1, PartnerOfferIntegrationTest.key()).andExpect(status().isOk());
		jdbcTemplate.update("UPDATE moving_match SET offer_valid_until = TIMESTAMP '2020-01-01 00:00:00' WHERE state = 'PENDING'");
		for (int i = 0; i < 2; i++) read(owner, "/api/matches").andExpect(status().isOk());
		only(owner, "MATCH_EXPIRED");
		only(partnerB, "MATCH_EXPIRED");
	}

	/** 모집 마감은 요청마다 한 번, 견적 만료는 유효기간마다 한 번이다. 둘은 서로 영향을 주지 않는다. */
	@Test
	void closingAndOfferExpiryAreSeparate() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		clear();
		expire(offerId, 5);
		for (int i = 0; i < 2; i++) offerExpiryService.announceExpired();
		assertThat(typesOf(owner)).containsExactly("OFFER_EXPIRED");
		assertThat(only(partnerA, "OFFER_EXPIRED")).containsEntry("SCREEN", "PARTNER_OFFER").containsEntry("OFFER_ID", offerId);
		assertThat(typesOf(partnerB)).isEmpty();
		expire(offerId, 2);
		offerExpiryService.announceExpired();
		assertThat(typesOf(partnerA)).containsExactly("OFFER_EXPIRED", "OFFER_EXPIRED");

		clear();
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00'");
		quoteRequestService.closeAllExpired();
		quoteRequestService.closeAllExpired();
		read(owner, "/api/projects/" + projectId + "/quote-requests").andExpect(status().isOk());
		assertThat(only(owner, "QUOTE_REQUEST_CLOSED")).containsEntry("SCREEN", "QUOTE_REQUEST");
		assertThat(typesOf(partnerB)).isEmpty();

		clear();
		select(requestId, offerB).andExpect(status().isOk());
		clear();
		expire(offerB, 1);
		offerExpiryService.announceExpired();
		assertThat(typesOf(partnerB)).isEmpty();
		jdbcTemplate.update("UPDATE quote_request SET status = 'CANCELLED'");
		jdbcTemplate.update("DELETE FROM moving_match_event");
		jdbcTemplate.update("DELETE FROM moving_match");
		offerExpiryService.announceExpired();
		assertThat(typesOf(partnerB)).isEmpty();
	}

	/** 이사 전날 09시(한국 시간)부터 확정된 이사의 양쪽에 한 번 보낸다. */
	@Test
	void confirmedMoveRemindsBothSidesOnce() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		LocalDateTime nine = today().plusDays(9).atTime(9, 0);
		clear();
		reminderScheduler.runAt(nine.minusMinutes(1));
		reminderScheduler.runAt(nine.minusDays(1));
		reminderScheduler.runAt(nine.plusDays(1));
		assertThat(typesOf(owner)).isEmpty();
		for (int i = 0; i < 3; i++) reminderScheduler.runAt(nine.plusHours(i));
		assertThat(only(owner, "MOVE_REMINDER")).containsEntry("SCREEN", "MATCH").containsEntry("MATCH_ID", matchId);
		assertThat(only(partnerA, "MOVE_REMINDER")).containsEntry("SCREEN", "PARTNER_MATCH");
		assertThat(typesOf(partnerB)).isEmpty();
	}

	/** 대상을 찾은 뒤에 취소되거나 이사일이 바뀌면 보내지 않는다. */
	@Test
	void reminderRechecksTheMatchBeforeSending() throws Exception {
		long requestId = publishedRequest();
		confirmed(requestId);
		LocalDate moveDate = today().plusDays(10);
		MovingMatch found = matchRepository.findConfirmedOn(moveDate).getFirst();
		clear();
		for (String state : List.of("CANCEL_PENDING", "CANCELLED", "IN_PROGRESS")) {
			jdbcTemplate.update("UPDATE moving_match SET state = ?", state);
			reminderService.remind(found, moveDate);
			reminderScheduler.runAt(moveDate.minusDays(1).atTime(10, 0));
		}
		jdbcTemplate.update("UPDATE moving_match SET state = 'CONFIRMED'");
		jdbcTemplate.update("UPDATE quote_request SET move_date = ?", moveDate.plusDays(3));
		reminderService.remind(found, moveDate);
		assertThat(typesOf(owner)).isEmpty();
		assertThat(typesOf(partnerA)).isEmpty();
		reminderScheduler.runAt(moveDate.plusDays(2).atTime(10, 0));
		assertThat(typesOf(owner)).containsExactly("MOVE_REMINDER");
	}

	/** 견적과 그 매칭의 유효기간을 몇 분 전으로 옮긴다. */
	void expire(long offerId, int minutesAgo) {
		LocalDateTime until = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(minutesAgo).truncatedTo(ChronoUnit.SECONDS);
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = ? WHERE id = ?", until, offerId);
		jdbcTemplate.update("UPDATE moving_match SET offer_valid_until = ? WHERE offer_id = ?", until, offerId);
	}

	void clear() {
		jdbcTemplate.update("DELETE FROM service_notification");
	}

	/** 받은 알림 종류(먼저 온 순) */
	List<String> typesOf(AppUser user) {
		return jdbcTemplate.queryForList("SELECT type FROM service_notification WHERE recipient_id = ? ORDER BY id",
			String.class, user.getId());
	}

	/** 그 종류의 알림이 하나뿐인지 확인하고 돌려준다. */
	Map<String, Object> only(AppUser user, String type) {
		return jdbcTemplate.queryForMap("SELECT * FROM service_notification WHERE recipient_id = ? AND type = ?",
			user.getId(), type);
	}
}
