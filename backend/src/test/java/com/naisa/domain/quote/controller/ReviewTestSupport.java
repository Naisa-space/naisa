package com.naisa.domain.quote.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.test.web.servlet.ResultActions;

import com.naisa.domain.user.domain.AppUser;

/** 리뷰 테스트의 공통 동작 */
abstract class ReviewTestSupport extends MatchTestSupport {

	static String reviewBody(String content) {
		return reviewBody(5, content);
	}

	static String reviewBody(Object rating, String content) {
		return "{\"rating\":" + rating + ",\"content\":\"" + content + "\"}";
	}

	static String reviewPath(Long project, long matchId) {
		return "/api/projects/" + project + "/matches/" + matchId + "/review";
	}

	ResultActions write(AppUser user, Long project, long matchId, String body) throws Exception {
		return mockMvc.perform(json(post(reviewPath(project, matchId)), user, body));
	}

	ResultActions edit(AppUser user, long reviewId, String body) throws Exception {
		return mockMvc.perform(json(put("/api/reviews/" + reviewId), user, body));
	}

	ResultActions remove(AppUser user, long reviewId) throws Exception {
		return mockMvc.perform(bearer(delete("/api/reviews/" + reviewId), user).with(csrf()));
	}

	ResultActions answer(AppUser user, long reviewId, String content) throws Exception {
		return mockMvc.perform(json(put("/api/partner/reviews/" + reviewId + "/answer"), user, "{\"content\":\"" + content + "\"}"));
	}

	/** 요청자가 쓴 리뷰 ID */
	long written(Completed done, int rating) throws Exception {
		return data(write(owner, done.project(), done.matchId(), reviewBody(rating, "리뷰 " + rating))
			.andExpect(status().isOk())).get("id").asLong();
	}

	/** 새 프로젝트에서 그 업체와 이사를 마친 매칭 */
	Completed completedWith(AppUser partner) throws Exception {
		Long project = createProject(owner);
		long requestId = publishedRequest(project, "SEOUL", HOME, 10);
		long offerId = submitted(partner, requestId, 800_000);
		long matchId = data(select(owner, project, requestId, offerId, 1, PartnerOfferIntegrationTest.key())
			.andExpect(status().isOk())).get("id").asLong();
		for (String action : new String[] { "/accept", "/start", "/complete" }) {
			act(partner, PARTNER_MATCHES + matchId + action).andExpect(status().isOk());
		}
		return new Completed(project, matchId);
	}

	record Completed(Long project, long matchId) {
	}
}
