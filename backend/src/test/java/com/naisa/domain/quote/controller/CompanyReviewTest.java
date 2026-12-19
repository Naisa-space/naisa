package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 리뷰 작성·수정·삭제와 업체 답변 */
class CompanyReviewTest extends ReviewTestSupport {

	@Test
	void requesterWritesOneReviewAfterTheMove() throws Exception {
		Completed done = completedWith(partnerA);
		String path = reviewPath(done.project(), done.matchId());
		read(owner, path).andExpect(jsonPath("$.data.review").isEmpty()).andExpect(jsonPath("$.data.canWrite").value(true));
		write(owner, done.project(), done.matchId(), reviewBody(" 친절했어요 ")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content").value("친절했어요")).andExpect(jsonPath("$.data.rating").value(5))
			.andExpect(jsonPath("$.data.updatedAt").isEmpty());
		write(owner, done.project(), done.matchId(), reviewBody("또 써요")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REVIEW_409"));
		read(owner, path).andExpect(jsonPath("$.data.review.content").value("친절했어요"))
			.andExpect(jsonPath("$.data.canWrite").value(false));
		assertThat(count("SELECT COUNT(*) FROM company_review WHERE company_id = ?", companyId(partnerA))).isEqualTo(1);
	}

	@Test
	void onlyTheAuthorEditsAndDeletes() throws Exception {
		Completed done = completedWith(partnerA);
		long reviewId = written(done, 2);
		String path = reviewPath(done.project(), done.matchId());
		read(owner, path).andExpect(jsonPath("$.data.canEdit").value(true));
		for (AppUser other : new AppUser[] { partnerA, partnerB, completedUser("외부인") }) {
			edit(other, reviewId, reviewBody(5, "고침")).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.code").value("REVIEW_403"));
			remove(other, reviewId).andExpect(status().isForbidden());
		}
		edit(owner, reviewId, reviewBody(6, "고침")).andExpect(status().isBadRequest());
		edit(owner, reviewId, reviewBody(4, "고침")).andExpect(jsonPath("$.data.rating").value(4))
			.andExpect(jsonPath("$.data.content").value("고침")).andExpect(jsonPath("$.data.updatedAt").isNotEmpty());
		remove(owner, reviewId).andExpect(status().isOk());
		remove(owner, reviewId).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("REVIEW_404"));
		edit(owner, reviewId, reviewBody(4, "고침")).andExpect(status().isNotFound());
		read(owner, path).andExpect(jsonPath("$.data.canWrite").value(true));
		assertThat(written(done, 3)).isNotEqualTo(reviewId);
	}

	/** 평점은 1~5점 정수다. */
	@Test
	void ratingIsAnIntegerFromOneToFive() throws Exception {
		Completed done = completedWith(partnerA);
		for (Object rating : new Object[] { 0, 6, -1, 4.5, "null", "\"높음\"" }) {
			write(owner, done.project(), done.matchId(), reviewBody(rating, "평점")).andExpect(status().isBadRequest());
		}
		assertThat(count("SELECT COUNT(*) FROM company_review")).isZero();
		write(owner, done.project(), done.matchId(), reviewBody(1, "평점")).andExpect(jsonPath("$.data.rating").value(1));
	}

	@Test
	void writingRequiresTheRequesterAndACompletedMatch() throws Exception {
		long requestId = publishedRequest();
		long matchId = confirmed(requestId);
		AppUser editor = member("편집자", "EDITOR");
		write(owner, projectId, matchId, reviewBody("아직이에요")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REVIEW_STATE_409"));
		read(owner, reviewPath(projectId, matchId)).andExpect(jsonPath("$.data.canWrite").value(false));
		jdbcTemplate.update("UPDATE moving_match SET state = 'COMPLETED' WHERE id = ?", matchId);
		for (AppUser other : new AppUser[] { editor, partnerA, completedUser("외부인") }) {
			write(other, projectId, matchId, reviewBody("대신 써요")).andExpect(status().isForbidden());
		}
		read(editor, reviewPath(projectId, matchId)).andExpect(jsonPath("$.data.canWrite").value(false));
		write(owner, createProject(owner), matchId, reviewBody("다른 프로젝트")).andExpect(status().isNotFound());
		for (String body : new String[] { "{}", reviewBody("  "), reviewBody("가".repeat(1001)) }) {
			write(owner, projectId, matchId, body).andExpect(status().isBadRequest());
		}
		assertThat(count("SELECT COUNT(*) FROM company_review")).isZero();
	}
}
