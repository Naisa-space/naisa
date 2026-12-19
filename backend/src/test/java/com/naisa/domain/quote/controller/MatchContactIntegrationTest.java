package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 연락처·상세 주소·현장 배치도는 확정된 당사자에게만 열린다 */
class MatchContactIntegrationTest extends MatchTestSupport {

	@Test
	void contactsOpenOnlyBetweenConfirmationAndCancel() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		submitted(partnerB, requestId, 700_000);
		long matchId = selected(requestId, offerId);
		String own = matches(projectId) + matchId;
		forbidden(owner, own + "/contact");
		forbidden(partnerA, PARTNER_MATCHES + matchId + "/contact");

		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		read(owner, own + "/contact").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.companyName").value("가이사"))
			.andExpect(jsonPath("$.data.phone").value("010-1234-5678"));
		read(partnerA, PARTNER_MATCHES + matchId + "/contact").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("이사고객"))
			.andExpect(jsonPath("$.data.phone").value("010-9999-8888"))
			.andExpect(jsonPath("$.data.origin.address").value("비밀로 152"))
			.andExpect(jsonPath("$.data.origin.addressDetail").value("1201호"))
			.andExpect(jsonPath("$.data.destination.postalCode").value("13529"));

		// 다른 업체·참여자·외부인에게는 열리지 않고, 목록과 상세에도 담기지 않는다.
		read(partnerB, PARTNER_MATCHES + matchId + "/contact").andExpect(status().isNotFound());
		for (AppUser user : new AppUser[] {member("편집", "EDITOR"), partnerB}) {
			read(user, own + "/contact").andExpect(status().isForbidden());
		}
		String open = body(partnerA, "/api/partner/matches") + body(partnerA, PARTNER_MATCHES + matchId) + body(owner, own);
		assertThat(open).doesNotContain("010-", "비밀로", "1201호", "이사고객");

		act(owner, own + "/cancel-request").andExpect(status().isOk());
		read(partnerA, PARTNER_MATCHES + matchId + "/contact").andExpect(status().isOk());
		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request/accept").andExpect(status().isOk());
		forbidden(owner, own + "/contact");
		forbidden(partnerA, PARTNER_MATCHES + matchId + "/contact");
		assertThat(count("SELECT COUNT(*) FROM moving_match WHERE contact_phone IS NOT NULL")).isZero();
	}

	@Test
	void suspendedCompanyLosesAccess() throws Exception {
		long matchId = confirmed(publishedRequest());
		setCompany(partnerA, "service_status", "SUSPENDED");
		read(partnerA, PARTNER_MATCHES + matchId + "/contact").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
	}

	@Test
	void selectionNeedsValidContact() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		for (String contact : new String[] {"\"contactName\":\"\",\"contactPhone\":\"01099998888\"",
			"\"contactName\":\"고객\",\"contactPhone\":\"1234\"", "\"contactName\":\"고객\""}) {
			mockMvc.perform(json(post("/api/projects/" + projectId + "/quote-requests/" + requestId + "/matches"), owner,
				"{\"selectKey\":\"" + PartnerOfferIntegrationTest.key() + "\",\"offerId\":" + offerId
					+ ",\"offerRevision\":1," + contact + "}")).andExpect(status().isBadRequest());
		}
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isZero();
	}

	/** 배치도는 게시할 때 고정한 값이며, 취소되면 매칭 경로와 견적 요청 경로가 모두 닫힌다. */
	@Test
	void siteLayoutFollowsConfirmedMatch() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		String layout = PARTNER_MATCHES + matchId + "/layout";
		forbidden(partnerA, layout);
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		String pinned = body(partnerA, layout);
		assertThat(pinned).contains("\"pages\"").doesNotContain("imageUrl", "versionId");
		jdbcTemplate.update("UPDATE workspace_document SET pages = '[]' WHERE project_id = ?", projectId);
		assertThat(body(partnerA, layout)).isEqualTo(pinned);
		read(partnerB, layout).andExpect(status().isNotFound());

		act(partnerA, PARTNER_MATCHES + matchId + "/cancel-request").andExpect(status().isOk());
		act(owner, matches(projectId) + matchId + "/cancel-request/accept").andExpect(status().isOk());
		forbidden(partnerA, layout);
		read(partnerA, REQUESTS + "/" + requestId + "/layout").andExpect(status().isNotFound());
	}

	private void forbidden(AppUser user, String path) throws Exception {
		read(user, path).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("MATCH_CONTACT_403"));
	}

	private String body(AppUser user, String path) throws Exception {
		return read(user, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}
}
