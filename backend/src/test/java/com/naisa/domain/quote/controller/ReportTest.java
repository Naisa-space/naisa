package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 신고 접수와 관리자 처리 */
class ReportTest extends AdminOperationTestSupport {

	@Test
	void memberReportsCompanyOnceUntilHandled() throws Exception {
		long reportId = reported(owner, companyReport(partnerA));
		report(owner, companyReport(partnerA)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_409"));
		report(partnerB, companyReport(partnerA)).andExpect(status().isOk());
		handle(admin, reportId, "DISMISSED", "확인된 문제가 없음").andExpect(status().isOk());
		report(owner, companyReport(partnerA)).andExpect(status().isOk());
	}

	@Test
	void invalidTargetsAreRejected() throws Exception {
		report(partnerA, companyReport(partnerA)).andExpect(status().isBadRequest());
		report(owner, "{\"targetType\":\"COMPANY\",\"targetId\":999999,\"reason\":\"FRAUD\"}").andExpect(status().isNotFound());
		report(owner, "{\"targetType\":\"REVIEW\",\"targetId\":999999,\"reason\":\"ABUSE\"}").andExpect(status().isNotFound());
		report(owner, "{\"targetType\":\"COMPANY\",\"reason\":\"FRAUD\"}").andExpect(status().isBadRequest());
		report(owner, "{\"targetType\":\"COMPANY\",\"targetId\":" + companyId(partnerA) + ",\"reason\":\"OTHER\",\"detail\":\"  \"}")
			.andExpect(status().isBadRequest());
		assertThat(count("SELECT COUNT(*) FROM service_report")).isZero();
	}

	/** 업체는 자기를 고른 요청자만 매칭으로 신고한다. 회원 ID로는 신고할 수 없고 접수 결과에도 나오지 않는다. */
	@Test
	void companyReportsMemberOnlyThroughItsMatch() throws Exception {
		long matchId = confirmed(publishedRequest());
		String body = "{\"targetType\":\"MEMBER\",\"matchId\":" + matchId + ",\"reason\":\"NO_SHOW\"}";
		report(partnerB, body).andExpect(status().isNotFound());
		report(owner, body).andExpect(status().isForbidden());
		report(partnerA, "{\"targetType\":\"MEMBER\",\"targetId\":" + owner.getId() + ",\"reason\":\"ABUSE\"}")
			.andExpect(status().isBadRequest());
		long reportId = data(report(partnerA, body).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.targetId").doesNotExist())).get("id").asLong();
		read(admin, REPORTS + "/" + reportId).andExpect(jsonPath("$.data.targetUser.displayName").value("소유자"))
			.andExpect(jsonPath("$.data.matchId").value(matchId)).andExpect(jsonPath("$.data.company").isEmpty());
	}

	/** 작성자가 지운 리뷰도 신고한 순간의 본문이 남는다. */
	@Test
	void reviewReportKeepsReportedContent() throws Exception {
		long reviewId = written(completedWith(partnerA), 1);
		long reportId = reported(partnerA, reviewReport(reviewId));
		read(admin, REPORTS + "/" + reportId).andExpect(jsonPath("$.data.review.content").value("리뷰 1"))
			.andExpect(jsonPath("$.data.company.name").value("가이사"));
		remove(owner, reviewId).andExpect(status().isOk());
		read(admin, REPORTS + "/" + reportId).andExpect(jsonPath("$.data.review").isEmpty())
			.andExpect(jsonPath("$.data.reportedContent").value("리뷰 1"));
		handle(admin, reportId, "RESOLVED", "작성자가 삭제함").andExpect(status().isOk());
	}

	@Test
	void listFiltersAndHidesPersonalInformation() throws Exception {
		long first = reported(owner, companyReport(partnerA));
		reported(owner, companyReport(partnerB));
		handle(admin, first, "RESOLVED", "업체에 경고").andExpect(status().isOk());
		expectTotal(REPORTS, 2);
		expectTotal(REPORTS + "?status=RECEIVED", 1);
		expectTotal(REPORTS + "?targetType=COMPANY&targetId=" + companyId(partnerA), 1);
		expectTotal(REPORTS + "?targetType=REVIEW", 0);
		expectTotal(REPORTS + "?basis=HANDLED", 1);
		assertThat(read(admin, REPORTS).andReturn().getResponse().getContentAsString())
			.contains("가이사").doesNotContain("소유자", "@example.com", "추가금을 요구");
		assertThat(read(admin, REPORTS + "/" + first).andReturn().getResponse().getContentAsString())
			.contains("소유자", "추가금을 요구").doesNotContain("@example.com", "010-1234-5678");
	}

	/** 같은 결과를 반복하면 처음 결과를 돌려주고, 다른 결과는 409다. 이력은 한 줄이다. */
	@Test
	void repeatedHandlingKeepsFirstResult() throws Exception {
		long reportId = reported(owner, companyReport(partnerA));
		handle(admin, reportId, "RECEIVED", "사유").andExpect(status().isBadRequest());
		handle(admin, reportId, "RESOLVED", " ").andExpect(status().isBadRequest());
		handle(admin, reportId, "RESOLVED", "첫 처리").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.handledBy.id").value(admin.getId()))
			.andExpect(jsonPath("$.data.handledAt").isNotEmpty());
		handle(admin, reportId, "RESOLVED", "두 번째").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.handleReason").value("첫 처리"));
		handle(admin, reportId, "DISMISSED", "뒤집기").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_STATE_409"));
		read(admin, REPORTS + "/" + reportId).andExpect(jsonPath("$.data.history.length()").value(1))
			.andExpect(jsonPath("$.data.history[0].action").value("REPORT_RESOLVE"))
			.andExpect(jsonPath("$.data.history[0].beforeState").value("RECEIVED"))
			.andExpect(jsonPath("$.data.history[0].reason").value("첫 처리"));
	}

	@Test
	void concurrentRequestsLeaveOneReportAndOneResult() throws Exception {
		assertThat(PartnerOfferIntegrationTest.together(4, i -> report(owner, companyReport(partnerA))))
			.containsOnly(200, 409).containsOnlyOnce(200);
		Long reportId = jdbcTemplate.queryForObject("SELECT id FROM service_report", Long.class);
		AppUser other = completedUser("다른 관리자");
		jdbcTemplate.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", other.getId());
		List<Integer> statuses = PartnerOfferIntegrationTest.together(6,
			i -> handle(i % 2 == 0 ? admin : other, reportId, i % 2 == 0 ? "RESOLVED" : "DISMISSED", "처리 " + i));
		assertThat(statuses).containsOnly(200, 409);
		assertThat(count("SELECT COUNT(*) FROM admin_audit_log")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM service_report s JOIN admin_audit_log a ON a.target_id = s.id "
			+ "AND a.after_state = s.status AND a.admin_id = s.handled_by AND a.reason = s.handle_reason")).isEqualTo(1);
	}
}
