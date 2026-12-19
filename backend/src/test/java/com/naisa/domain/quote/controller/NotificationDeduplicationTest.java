package com.naisa.domain.quote.controller;

import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.key;
import static com.naisa.domain.quote.controller.PartnerOfferIntegrationTest.together;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.service.NotificationService;
import com.naisa.domain.quote.service.MatchExpiryService;
import com.naisa.domain.quote.service.MoveReminderScheduler;
import com.naisa.domain.quote.service.OfferExpiryService;
import com.naisa.domain.quote.service.QuoteRequestService;
import com.naisa.domain.user.domain.AppUser;

/** 같은 사건이 겹치거나 되풀이돼도 수신자마다 알림이 한 번만 남는지 */
class NotificationDeduplicationTest extends MatchTestSupport {

	private static final LocalDateTime PAST = LocalDateTime.of(2020, 1, 1, 0, 0);

	@Autowired NotificationService notificationService;
	@Autowired QuoteRequestService quoteRequestService;
	@Autowired OfferExpiryService offerExpiryService;
	@Autowired MatchExpiryService matchExpiryService;
	@Autowired MoveReminderScheduler reminderScheduler;

	/** 먼저 조회하는 검사를 동시에 지나쳐도 UK가 하나만 남기고, 진 쪽도 오류가 나지 않는다. */
	@RepeatedTest(3)
	void concurrentSendsOfOneEventStoreOnce() throws Exception {
		run(8, () -> notificationService.send(owner.getId(), NotificationType.MOVE_REMINDER, "match:1:move:2027-03-01",
			NotificationTarget.match(projectId, 1L), "본문"));
		assertThat(sent(owner, "MOVE_REMINDER")).isEqualTo(1);
	}

	@Test
	void repeatedRequestsNotifyOnce() throws Exception {
		long requestId = publishedRequest();
		String publish = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/publish";
		assertThat(together(4, i -> mockMvc.perform(bearer(post(publish), owner).with(csrf())))).containsOnly(200);
		String submitKey = key();
		assertThat(together(4, i -> submit(partnerA, requestId, submitKey, offerBody(800_000)))).containsOnly(200);
		long offerId = data(submit(partnerA, requestId, submitKey, offerBody(800_000))).get("id").asLong();
		String selectKey = key();
		assertThat(together(4, i -> select(owner, projectId, requestId, offerId, 1, selectKey))).containsOnly(200);
		long matchId = data(select(owner, projectId, requestId, offerId, 1, selectKey)).get("id").asLong();
		assertThat(together(4, i -> act(partnerA, PARTNER_MATCHES + matchId + "/accept"))).containsOnly(200);
		assertThat(sent(partnerA, "QUOTE_REQUEST_RECEIVED")).isEqualTo(1);
		assertThat(sent(owner, "OFFER_RECEIVED")).isEqualTo(1);
		assertThat(sent(partnerA, "MATCH_REQUESTED")).isEqualTo(1);
		assertThat(sent(owner, "MATCH_ACCEPTED")).isEqualTo(1);
	}

	@Test
	void overlappingSchedulersNotifyOnce() throws Exception {
		long requestId = publishedRequest();
		long offerA = submitted(partnerA, requestId, 800_000);
		long offerB = submitted(partnerB, requestId, 700_000);
		selected(requestId, offerA);
		jdbcTemplate.update("UPDATE quote_request SET closes_at = ?", PAST);
		jdbcTemplate.update("UPDATE moving_match SET offer_valid_until = ?", PAST);
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = ? WHERE id = ?",
			LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(1), offerB);
		for (int again = 0; again < 2; again++) {
			run(4, quoteRequestService::closeAllExpired);
			run(4, matchExpiryService::expireOverdue);
			run(4, offerExpiryService::announceExpired);
		}
		for (String type : List.of("QUOTE_REQUEST_CLOSED", "MATCH_EXPIRED", "OFFER_EXPIRED")) {
			assertThat(sent(owner, type)).as(type).isEqualTo(1);
		}
		assertThat(sent(partnerA, "MATCH_EXPIRED")).isEqualTo(1);
		assertThat(sent(partnerB, "OFFER_EXPIRED")).isEqualTo(1);
	}

	@Test
	void overlappingRemindersNotifyOnceAndStayPrivate() throws Exception {
		confirmed(publishedRequest());
		LocalDateTime due = today().plusDays(9).atTime(9, 0);
		for (int again = 0; again < 2; again++) run(4, () -> reminderScheduler.runAt(due));
		assertThat(sent(owner, "MOVE_REMINDER")).isEqualTo(1);
		assertThat(sent(partnerA, "MOVE_REMINDER")).isEqualTo(1);
		Long id = jdbcTemplate.queryForObject(
			"SELECT id FROM service_notification WHERE recipient_id = ? AND type = 'MOVE_REMINDER'", Long.class, owner.getId());
		mockMvc.perform(bearer(post("/api/notifications/" + id + "/read"), partnerA).with(csrf()))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("NOTIFICATION_404"));
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service_notification WHERE id = ? AND read_at IS NULL",
			Integer.class, id)).isEqualTo(1);
	}

	private int sent(AppUser user, String type) {
		return count("SELECT COUNT(*) FROM service_notification WHERE recipient_id = ? AND type = ?", user.getId(), type);
	}

	/** 같은 순간에 실행하고 하나라도 실패하면 테스트를 실패시킨다. */
	private static void run(int threads, Runnable task) throws Exception {
		var start = new java.util.concurrent.CountDownLatch(1);
		try (var pool = java.util.concurrent.Executors.newFixedThreadPool(threads)) {
			var futures = java.util.stream.IntStream.range(0, threads).mapToObj(i -> pool.submit(() -> {
				start.await();
				task.run();
				return null;
			})).toList();
			start.countDown();
			for (var future : futures) future.get(30, java.util.concurrent.TimeUnit.SECONDS);
		}
	}
}
