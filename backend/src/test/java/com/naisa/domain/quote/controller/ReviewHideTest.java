package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.naisa.domain.user.domain.AppUser;

/** 관리자 리뷰 숨김과 공개 조회·평점 반영 */
class ReviewHideTest extends AdminOperationTestSupport {

	ResultActions hide(AppUser user, long reviewId, String reason) throws Exception {
		return mockMvc.perform(json(post("/api/admin/reviews/" + reviewId + "/hide"), user, "{\"reason\":\"" + reason + "\"}"));
	}

	/** 숨긴 리뷰는 프로필·목록·받은 견적·업체의 받은 리뷰에서 사라지고 평점도 남은 리뷰로만 구한다. */
	@Test
	void hiddenReviewLeavesPublicViewsAndRating() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 900_000);
		written(completedWith(partnerA), 5);
		long bad = written(completedWith(partnerA), 1);
		String profile = "/api/partner-companies/" + companyId(partnerA);
		String offers = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers";
		read(owner, profile).andExpect(jsonPath("$.data.rating").value(3.0)).andExpect(jsonPath("$.data.reviewCount").value(2));

		hide(admin, bad, "욕설").andExpect(status().isOk()).andExpect(jsonPath("$.data.hiddenReason").value("욕설"));

		read(owner, profile).andExpect(jsonPath("$.data.rating").value(5.0)).andExpect(jsonPath("$.data.reviewCount").value(1));
		read(owner, offers).andExpect(jsonPath("$.data.offers[0].company.rating").value(5.0))
			.andExpect(jsonPath("$.data.offers[0].company.reviewCount").value(1));
		for (String path : new String[] { profile + "/reviews", "/api/partner/reviews" }) {
			read(partnerA, path).andExpect(jsonPath("$.data.totalElements").value(1))
				.andExpect(jsonPath("$.data.content[0].rating").value(5));
		}
		answer(partnerA, bad, "답변").andExpect(status().isNotFound());
		report(partnerB, reviewReport(bad)).andExpect(status().isNotFound());
	}

	/** 남은 리뷰가 없으면 평점 없음이다. */
	@Test
	void hidingLastReviewClearsRating() throws Exception {
		hide(admin, written(completedWith(partnerA), 1), "허위").andExpect(status().isOk());
		read(owner, "/api/partner-companies/" + companyId(partnerA)).andExpect(jsonPath("$.data.rating").isEmpty())
			.andExpect(jsonPath("$.data.reviewCount").value(0));
	}

	/** 원본·답변은 남고, 작성자는 볼 수만 있으며 지우고 다시 쓸 수 없다. */
	@Test
	void originalIsKeptAndLockedForAuthor() throws Exception {
		Completed done = completedWith(partnerA);
		AppUser viewer = completedUser("참여자");
		jdbcTemplate.update("INSERT INTO project_member (project_id, user_id, role, joined_at) VALUES (?, ?, 'VIEWER', CURRENT_TIMESTAMP)",
			done.project(), viewer.getId());
		long reviewId = written(done, 2);
		answer(partnerA, reviewId, "감사합니다").andExpect(status().isOk());
		hide(admin, reviewId, "허위 사실").andExpect(status().isOk());

		edit(owner, reviewId, reviewBody("고침")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REVIEW_HIDDEN_409"));
		remove(owner, reviewId).andExpect(status().isConflict());
		write(owner, done.project(), done.matchId(), reviewBody("다시")).andExpect(status().isConflict());
		read(owner, reviewPath(done.project(), done.matchId())).andExpect(jsonPath("$.data.hidden").value(true))
			.andExpect(jsonPath("$.data.canEdit").value(false)).andExpect(jsonPath("$.data.review.content").value("리뷰 2"));
		read(viewer, reviewPath(done.project(), done.matchId())).andExpect(jsonPath("$.data.hidden").value(true))
			.andExpect(jsonPath("$.data.review").isEmpty());
		assertThat(count("SELECT COUNT(*) FROM company_review WHERE id = ? AND content = '리뷰 2' AND answer = '감사합니다'",
			reviewId)).isEqualTo(1);
	}

	/** 반복하거나 동시에 숨겨도 처음 사유가 남고 이력은 한 줄이다. */
	@Test
	void repeatedHideKeepsFirstHistory() throws Exception {
		long reviewId = written(completedWith(partnerA), 1);
		assertThat(PartnerOfferIntegrationTest.together(4, i -> hide(admin, reviewId, "사유 " + i))).containsOnly(200);
		assertThat(count("SELECT COUNT(*) FROM admin_audit_log a JOIN company_review r ON r.id = a.target_id "
			+ "AND a.reason = r.hidden_reason AND a.admin_id = r.hidden_by WHERE a.action = 'REVIEW_HIDE'")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM admin_audit_log")).isEqualTo(1);
		hide(admin, 999_999, "없음").andExpect(status().isNotFound());
		hide(admin, reviewId, " ").andExpect(status().isBadRequest());
	}
}
