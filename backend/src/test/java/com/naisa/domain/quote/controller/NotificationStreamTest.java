package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.service.NotificationService;
import com.naisa.domain.user.domain.AppUser;

/** 접속 중인 본인에게만, 저장이 커밋된 뒤에 보낸다. */
class NotificationStreamTest extends MatchTestSupport {

	@Autowired NotificationService notificationService;
	@Autowired TransactionTemplate transactionTemplate;

	@Test
	void pushesToTheConnectedRecipientOnly() throws Exception {
		MockHttpServletResponse ownerStream = connect(owner);
		MockHttpServletResponse partnerStream = connect(partnerB);
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 800_000);
		waitUntil(() -> text(ownerStream).contains("OFFER_RECEIVED"));
		waitUntil(() -> text(partnerStream).contains("QUOTE_REQUEST_RECEIVED"));
		Long id = jdbcTemplate.queryForObject("SELECT id FROM service_notification WHERE recipient_id = ?", Long.class,
			owner.getId());
		assertThat(text(ownerStream)).contains("event:ready", "event:notification", "id:" + id, "\"id\":" + id)
			.doesNotContain("QUOTE_REQUEST_RECEIVED");
		assertThat(text(partnerStream)).doesNotContain("OFFER_RECEIVED");
		assertThat(ownerStream.getHeader("X-Accel-Buffering")).isEqualTo("no");
	}

	@Test
	void rolledBackNotificationIsNeverPushed() throws Exception {
		MockHttpServletResponse stream = connect(owner);
		transactionTemplate.executeWithoutResult(status -> {
			send("롤백");
			status.setRollbackOnly();
		});
		transactionTemplate.executeWithoutResult(status -> {
			send("커밋");
			assertThat(text(stream)).doesNotContain("커밋");
		});
		waitUntil(() -> text(stream).contains("커밋"));
		assertThat(text(stream)).doesNotContain("롤백");
	}

	@Test
	void requiresLogin() throws Exception {
		mockMvc.perform(get("/api/notifications/stream")).andExpect(status().isUnauthorized());
	}

	private void send(String body) {
		notificationService.send(owner.getId(), NotificationType.OFFER_RECEIVED, body, NotificationTarget.offer(1L, 1L, 1L), body);
	}

	private MockHttpServletResponse connect(AppUser user) throws Exception {
		return mockMvc.perform(bearer(get("/api/notifications/stream"), user)).andExpect(status().isOk())
			.andExpect(request().asyncStarted()).andReturn().getResponse();
	}

	private static String text(MockHttpServletResponse response) {
		return new String(response.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
	}

	private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
		while (!condition.getAsBoolean()) {
			assertThat(System.nanoTime()).as("10초 안에 전송").isLessThan(deadline);
			Thread.sleep(20);
		}
	}
}
