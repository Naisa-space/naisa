package com.naisa.domain.quote.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.test.web.servlet.ResultActions;

import com.naisa.domain.user.domain.AppUser;

/** 매칭 테스트의 공통 동작 */
abstract class MatchTestSupport extends PartnerQuoteTestSupport {

	static final String PARTNER_MATCHES = "/api/partner/matches/";

	String matches(Long project) {
		return "/api/projects/" + project + "/matches/";
	}

	ResultActions select(AppUser user, Long project, long requestId, long offerId, int revision, String key) throws Exception {
		return mockMvc.perform(json(post("/api/projects/" + project + "/quote-requests/" + requestId + "/matches"), user,
			"{\"selectKey\":\"%s\",\"offerId\":%d,\"offerRevision\":%d,\"contactName\":\"이사고객\",\"contactPhone\":\"01099998888\"}".formatted(key, offerId, revision)));
	}

	ResultActions select(long requestId, long offerId) throws Exception {
		return select(owner, projectId, requestId, offerId, 1, PartnerOfferIntegrationTest.key());
	}

	/** 선택까지 마친 매칭 ID */
	long selected(long requestId, long offerId) throws Exception {
		return data(select(requestId, offerId).andExpect(status().isOk())).get("id").asLong();
	}

	/** 이 프로젝트에 역할을 가진 회원 */
	AppUser member(String name, String role) {
		AppUser user = completedUser(name);
		jdbcTemplate.update(
			"INSERT INTO project_member (project_id, user_id, role, joined_at) VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
			projectId, user.getId(), role);
		return user;
	}

	ResultActions act(AppUser user, String path) throws Exception {
		return mockMvc.perform(json(post(path), user, "{\"reason\":\"일정이 바뀌었습니다\"}"));
	}

	/** 요청 게시부터 partnerA의 수락까지 마친 매칭 ID */
	long confirmed(long requestId) throws Exception {
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		return matchId;
	}

	String stateOf(long matchId) {
		return jdbcTemplate.queryForObject("SELECT state FROM moving_match WHERE id = ?", String.class, matchId);
	}

	String requestStatus(long requestId) {
		return jdbcTemplate.queryForObject("SELECT status FROM quote_request WHERE id = ?", String.class, requestId);
	}
}
