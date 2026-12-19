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

	/** 평균과 리뷰 수는 같은 리뷰에서 구하고, 작성·수정·삭제가 프로필·견적·정렬에 바로 반영된다. */
	@Test
	void ratingFollowsEveryChange() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 900_000);
		submitted(partnerB, requestId, 800_000);
		String offers = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers?sort=RATING";
		rating(partnerA, null, 0);
		read(owner, offers).andExpect(jsonPath("$.data.offers[0].company.name").value("나이사"))
			.andExpect(jsonPath("$.data.offers[0].company.reviewCount").value(0));
		long first = written(completedWith(partnerA), 5);
		written(completedWith(partnerA), 4);
		written(completedWith(partnerA), 4);
		rating(partnerA, 4.3, 3);
		written(completedWith(partnerB), 4);
		read(owner, offers).andExpect(jsonPath("$.data.offers[0].company.name").value("가이사"))
			.andExpect(jsonPath("$.data.offers[0].company.id").value(companyId(partnerA)))
			.andExpect(jsonPath("$.data.offers[0].company.rating").value(4.3))
			.andExpect(jsonPath("$.data.offers[0].company.reviewCount").value(3));
		edit(owner, first, reviewBody(1, "고침")).andExpect(status().isOk());
		rating(partnerA, 3.0, 3);
		read(owner, offers).andExpect(jsonPath("$.data.offers[0].company.name").value("나이사"));
		remove(owner, first).andExpect(status().isOk());
		rating(partnerA, 4.0, 2);
		read(owner, "/api/partner-companies/" + companyId(partnerA) + "/reviews?size=1")
			.andExpect(jsonPath("$.data.totalElements").value(2)).andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1));
	}

	@Test
	void reviewedCompanyAnswers() throws Exception {
		Completed done = completedWith(partnerA);
		long reviewId = written(done, 3);
		read(partnerA, "/api/partner/reviews?answered=false").andExpect(jsonPath("$.data.content[0].id").value(reviewId));
		answer(partnerA, reviewId, "<b>감사합니다</b>").andExpect(jsonPath("$.data.answer.content").value("<b>감사합니다</b>"))
			.andExpect(jsonPath("$.data.answer.updatedAt").isEmpty()).andExpect(jsonPath("$.data.updatedAt").isEmpty());
		answer(partnerA, reviewId, "고친 답변").andExpect(jsonPath("$.data.answer.updatedAt").isNotEmpty());
		answer(partnerA, reviewId, " ").andExpect(status().isBadRequest());
		edit(owner, reviewId, reviewBody(5, "고침")).andExpect(jsonPath("$.data.answer.content").value("고친 답변"));
		read(partnerA, "/api/partner/reviews?answered=false").andExpect(jsonPath("$.data.totalElements").value(0));
		read(partnerB, "/api/partner/reviews").andExpect(jsonPath("$.data.totalElements").value(0));
		read(owner, "/api/partner-companies/" + companyId(partnerA) + "/reviews")
			.andExpect(jsonPath("$.data.content[0].answer.content").value("고친 답변"));
		remove(owner, reviewId).andExpect(status().isOk());
		written(done, 4);
		read(owner, reviewPath(done.project(), done.matchId())).andExpect(jsonPath("$.data.review.answer").isEmpty());
	}

	@Test
	void onlyTheReviewedOperableCompanyAnswers() throws Exception {
		long reviewId = written(completedWith(partnerA), 3);
		answer(partnerB, reviewId, "남의 리뷰").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("REVIEW_404"));
		answer(owner, reviewId, "요청자").andExpect(status().isForbidden());
		setCompany(partnerA, "service_status", "SUSPENDED");
		answer(partnerA, reviewId, "정지 중").andExpect(status().isForbidden());
		read(partnerA, "/api/partner/reviews").andExpect(status().isForbidden());
		assertThat(count("SELECT COUNT(*) FROM company_review WHERE answer IS NULL")).isEqualTo(1);
	}

	/** 프로필과 리뷰에는 요청자와 이사, 업체 담당자를 알 수 있는 값이 없다. */
	@Test
	void publicProfileHidesPrivateInformation() throws Exception {
		Completed done = completedWith(partnerA);
		written(done, 5);
		String path = "/api/partner-companies/" + companyId(partnerA);
		for (String url : new String[] { path, path + "/reviews" }) {
			String body = read(partnerB, url).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
			assertThat(body).doesNotContain("소유자", "이사고객", "01099998888", "비밀로", "authorId", "matchId", "projectId",
				"moveDate", "fromRegion", "010-1234-5678", "businessNumber", "phone", "representativeName", "managerId");
		}
		jdbcTemplate.update("UPDATE moving_company SET approval_status = 'PENDING' WHERE id = ?", companyId(partnerB));
		read(owner, "/api/partner-companies/" + companyId(partnerB)).andExpect(status().isNotFound());
		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path))
			.andExpect(status().isUnauthorized());
	}

	private void rating(AppUser partner, Double average, int count) throws Exception {
		var result = read(owner, "/api/partner-companies/" + companyId(partner))
			.andExpect(jsonPath("$.data.reviewCount").value(count));
		if (average == null) result.andExpect(jsonPath("$.data.rating").isEmpty());
		else result.andExpect(jsonPath("$.data.rating").value(average));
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

	/** 업체 담당자가 자기 업체와 매칭해도 자기 업체의 평점을 만들 수 없다. */
	@Test
	void managerCannotReviewTheirOwnCompany() throws Exception {
		Completed done = completedWith(partnerA);
		jdbcTemplate.update("UPDATE moving_company SET manager_id = ? WHERE id = ?", owner.getId(), companyId(partnerA));
		read(owner, reviewPath(done.project(), done.matchId())).andExpect(jsonPath("$.data.canWrite").value(false));
		write(owner, done.project(), done.matchId(), reviewBody("최고예요")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("REVIEW_403"));
		assertThat(count("SELECT COUNT(*) FROM company_review")).isZero();
	}

	/** 권한 규칙은 로그인과 매칭·프로젝트의 관계도 함께 본다. 다른 프로젝트의 완료 매칭 ID로는 닿지 못한다. */
	@Test
	void reviewIsVisibleToProjectMembersOnly() throws Exception {
		Completed done = completedWith(partnerA);
		written(done, 5);
		for (AppUser other : new AppUser[] { partnerA, partnerB, completedUser("외부인") }) {
			read(other, reviewPath(done.project(), done.matchId())).andExpect(status().isForbidden());
		}
		read(owner, reviewPath(projectId, done.matchId())).andExpect(status().isNotFound());
		read(owner, "/api/partner/reviews").andExpect(status().isForbidden());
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
