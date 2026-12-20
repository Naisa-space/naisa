package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DuplicateKeyException;

/** 리뷰·평점의 전체 흐름과 동시 요청 */
class CompanyReviewIntegrationTest extends ReviewTestSupport {

	/** 이사 완료 → 리뷰 → 프로필·견적 반영 → 업체 답변 → 수정 → 삭제 → 재집계 */
	@Test
	void reviewFlowsFromCompletionToAggregation() throws Exception {
		long requestId = publishedRequest();
		submitted(partnerA, requestId, 900_000);
		String offers = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers";
		Completed done = completedWith(partnerA);

		long reviewId = written(done, 4);
		expectRating(offers, 4.0, 1);
		answer(partnerA, reviewId, "감사합니다").andExpect(status().isOk());
		expectRating(offers, 4.0, 1);
		edit(owner, reviewId, reviewBody(2, "다시 생각해 보니")).andExpect(jsonPath("$.data.answer.content").value("감사합니다"));
		expectRating(offers, 2.0, 1);
		read(owner, "/api/projects/" + done.project() + "/matches/" + done.matchId())
			.andExpect(jsonPath("$.data.company.rating").value(2.0)).andExpect(jsonPath("$.data.company.reviewCount").value(1));
		remove(owner, reviewId).andExpect(status().isOk());
		expectRating(offers, null, 0);
	}

	/** 이사를 마친 상태가 아니면 어느 단계에서도 쓸 수 없다. */
	@ParameterizedTest
	@ValueSource(strings = { "PENDING", "CONFIRMED", "CANCEL_PENDING", "IN_PROGRESS", "REJECTED", "CANCELLED", "EXPIRED" })
	void reviewIsBlockedBeforeCompletion(String state) throws Exception {
		Completed done = completedWith(partnerA);
		jdbcTemplate.update("UPDATE moving_match SET state = ? WHERE id = ?", state, done.matchId());
		write(owner, done.project(), done.matchId(), reviewBody("아직이에요")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REVIEW_STATE_409"));
		assertThat(count("SELECT COUNT(*) FROM company_review")).isZero();
	}

	@Test
	void concurrentSubmitsLeaveOneReview() throws Exception {
		Completed done = completedWith(partnerA);
		List<Integer> statuses = PartnerOfferIntegrationTest.together(6,
			i -> write(owner, done.project(), done.matchId(), reviewBody(i % 5 + 1, "동시에 " + i)));
		assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
		assertThat(count("SELECT COUNT(*) FROM company_review")).isEqualTo(1);
	}

	/** 같은 매칭의 두 번째 리뷰와 범위를 벗어난 평점은 DB도 막는다. */
	@Test
	void databaseRejectsDuplicatesAndInvalidRatings() throws Exception {
		Completed done = completedWith(partnerA);
		written(done, 3);
		assertThatThrownBy(() -> jdbcTemplate.update("""
			INSERT INTO company_review (match_id, company_id, author_id, rating, content, created_at)
			SELECT match_id, company_id, author_id, rating, content, created_at FROM company_review"""))
			.isInstanceOf(DuplicateKeyException.class);
		assertThatThrownBy(() -> jdbcTemplate.update("UPDATE company_review SET rating = 6"))
			.isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
	}

	/** 동시에 여러 리뷰가 바뀌어도 평균과 리뷰 수는 남아 있는 리뷰와 같다. */
	@Test
	void aggregationMatchesRemainingReviewsAfterConcurrentChanges() throws Exception {
		long[] ids = new long[4];
		for (int i = 0; i < ids.length; i++) ids[i] = written(completedWith(partnerA), 5);
		assertThat(PartnerOfferIntegrationTest.together(4,
			i -> i < 2 ? remove(owner, ids[i]) : edit(owner, ids[i], reviewBody(i, "고침")))).containsOnly(200);
		read(owner, "/api/partner-companies/" + companyId(partnerA)).andExpect(jsonPath("$.data.rating").value(2.5))
			.andExpect(jsonPath("$.data.reviewCount").value(2));
	}

	private void expectRating(String offers, Double rating, int count) throws Exception {
		var profile = read(owner, "/api/partner-companies/" + companyId(partnerA))
			.andExpect(jsonPath("$.data.reviewCount").value(count));
		var offer = read(owner, offers).andExpect(jsonPath("$.data.offers[0].company.reviewCount").value(count));
		if (rating == null) {
			profile.andExpect(jsonPath("$.data.rating").isEmpty());
			offer.andExpect(jsonPath("$.data.offers[0].company.rating").isEmpty());
			return;
		}
		profile.andExpect(jsonPath("$.data.rating").value(rating));
		offer.andExpect(jsonPath("$.data.offers[0].company.rating").value(rating));
	}
}
