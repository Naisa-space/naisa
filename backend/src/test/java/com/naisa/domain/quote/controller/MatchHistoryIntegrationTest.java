package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** 사용자와 업체가 각자 자기 매칭의 목록과 이력만 본다 */
class MatchHistoryIntegrationTest extends MatchTestSupport {

	@Test
	void eachSideSeesOwnHistory() throws Exception {
		long requestId = publishedRequest();
		long offerB = submitted(partnerB, requestId, 700_000);
		long rejected = selected(requestId, offerB);
		act(partnerB, PARTNER_MATCHES + rejected + "/reject").andExpect(status().isOk());
		long matchId = confirmed(requestId);
		Long other = createProject(owner);
		long later = publishedRequest(other, "SEOUL", HOME, 5);
		long otherMatch = data(select(owner, other, later, submitted(partnerA, later, 800_000), 1,
			PartnerOfferIntegrationTest.key()).andExpect(status().isOk())).get("id").asLong();

		String mine = read(owner, "/api/matches").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.content[0].id").value(otherMatch))
			.andExpect(jsonPath("$.data.content[0].projectId").value(other))
			.andExpect(jsonPath("$.data.content[0].companyName").value("가이사"))
			.andReturn().getResponse().getContentAsString();
		assertThat(mine).doesNotContain("010-", "비밀로", "이사고객");
		read(owner, "/api/matches?state=REJECTED&state=CONFIRMED&sort=MOVE_DATE&size=1")
			.andExpect(jsonPath("$.data.totalElements").value(2)).andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1));
		read(member("보기", "VIEWER"), "/api/projects/" + projectId + "/matches").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2));
		read(partnerA, "/api/projects/" + projectId + "/matches").andExpect(status().isForbidden());
		read(partnerA, "/api/matches").andExpect(jsonPath("$.data.totalElements").value(0));

		// 업체: 이사일이 가까운 순, 자기 매칭만
		read(partnerA, "/api/partner/matches?sort=MOVE_DATE").andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].id").value(otherMatch))
			.andExpect(jsonPath("$.data.content[1].id").value(matchId))
			.andExpect(jsonPath("$.data.content[0].projectId").doesNotExist());
		read(partnerB, "/api/partner/matches").andExpect(jsonPath("$.data.content[0].state").value("REJECTED"));
	}

	@Test
	void detailTellsEveryChangeInOrder() throws Exception {
		long matchId = confirmed(publishedRequest());
		act(owner, matches(projectId) + matchId + "/cancel-request").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request/reject").andExpect(status().isOk());
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(jsonPath("$.data.history.length()").value(4))
			.andExpect(jsonPath("$.data.history[0].type").value("SELECT"))
			.andExpect(jsonPath("$.data.history[0].actor").value("REQUESTER"))
			.andExpect(jsonPath("$.data.history[1].state").value("CONFIRMED"))
			.andExpect(jsonPath("$.data.history[2].reason").value("일정이 바뀌었습니다"))
			.andExpect(jsonPath("$.data.history[3].type").value("REJECT_CANCEL"))
			.andExpect(jsonPath("$.data.history[3].actorId").doesNotExist());
	}
}
