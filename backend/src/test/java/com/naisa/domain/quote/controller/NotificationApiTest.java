package com.naisa.domain.quote.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.naisa.domain.user.domain.AppUser;

/** 본인 알림 목록·미확인 개수·읽음과 접근 차단 */
class NotificationApiTest extends MatchTestSupport {

	static final String NOTIFICATIONS = "/api/notifications";

	@Test
	void listsCountsAndReadsOwnNotifications() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		unread(owner, 2);
		long first = data(read(owner, NOTIFICATIONS + "?size=1").andExpect(jsonPath("$.data.content", hasSize(1))))
			.get("nextBefore").asLong();
		long older = data(read(owner, NOTIFICATIONS + "?size=1&before=" + first)
			.andExpect(jsonPath("$.data.content[0].type").value("OFFER_RECEIVED"))
			.andExpect(jsonPath("$.data.content[0].title").value("새 견적이 도착했어요"))
			.andExpect(jsonPath("$.data.content[0].read").value(false))
			.andExpect(jsonPath("$.data.content[0].target.screen").value("OFFER"))
			.andExpect(jsonPath("$.data.content[0].target.projectId").value(projectId))
			.andExpect(jsonPath("$.data.content[0].target.offerId").value(offerId))
			.andExpect(jsonPath("$.data.nextBefore").doesNotExist())).get("content").get(0).get("id").asLong();
		for (int i = 0; i < 2; i++) {
			markRead(owner, older).andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(1));
		}
		read(owner, NOTIFICATIONS + "?unreadOnly=true").andExpect(jsonPath("$.data.content", hasSize(1)))
			.andExpect(jsonPath("$.data.content[0].id").value(first));
		readAll(owner, "{\"upToId\":" + older + "}").andExpect(jsonPath("$.data.count").value(1));
		readAll(owner, "{\"upToId\":" + first + "}").andExpect(jsonPath("$.data.count").value(0));
		readAll(owner, "{}").andExpect(status().isBadRequest());
		read(owner, NOTIFICATIONS + "?size=0").andExpect(status().isBadRequest());
	}

	@Test
	void othersNotificationsAreUnreachable() throws Exception {
		publishedRequest();
		long id = data(read(partnerA, NOTIFICATIONS)).get("content").get(0).get("id").asLong();
		for (AppUser other : java.util.List.of(owner, partnerB)) {
			markRead(other, id).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("NOTIFICATION_404"));
		}
		readAll(owner, "{\"upToId\":" + Long.MAX_VALUE + "}").andExpect(status().isOk());
		unread(partnerA, 1);
		read(owner, NOTIFICATIONS).andExpect(jsonPath("$.data.content", hasSize(0)));
		mockMvc.perform(get(NOTIFICATIONS)).andExpect(status().isUnauthorized());
		mockMvc.perform(get(NOTIFICATIONS + "/unread-count")).andExpect(status().isUnauthorized());
		mockMvc.perform(bearer(post(NOTIFICATIONS + "/" + id + "/read"), partnerA)).andExpect(status().isForbidden());
		// 이용이 정지돼도 이미 받은 알림은 읽을 수 있다.
		setCompany(partnerA, "service_status", "SUSPENDED");
		markRead(partnerA, id).andExpect(jsonPath("$.data.count").value(0));
	}

	private void unread(AppUser user, int expected) throws Exception {
		read(user, NOTIFICATIONS + "/unread-count").andExpect(jsonPath("$.data.count").value(expected));
	}

	private ResultActions markRead(AppUser user, long id) throws Exception {
		return mockMvc.perform(bearer(post(NOTIFICATIONS + "/" + id + "/read"), user).with(csrf()));
	}

	private ResultActions readAll(AppUser user, String body) throws Exception {
		return mockMvc.perform(json(post(NOTIFICATIONS + "/read-all"), user, body));
	}
}
