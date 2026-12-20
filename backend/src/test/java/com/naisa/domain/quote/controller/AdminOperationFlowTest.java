package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.operation.service.OperationStatsService;
import com.naisa.domain.quote.service.AdminMatchBasis;
import com.naisa.domain.quote.service.AdminMatchService;
import com.naisa.domain.quote.service.AdminQuoteFilter;
import com.naisa.domain.quote.service.AdminQuoteService;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.service.AdminReportBasis;
import com.naisa.domain.report.service.AdminReportService;
import com.naisa.domain.review.service.ReviewModerationService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 관리자 운영 기능의 접근 제어와 전체 흐름 */
class AdminOperationFlowTest extends AdminOperationTestSupport {

	@Autowired AdminQuoteService quoteService;
	@Autowired AdminMatchService matchService;
	@Autowired AdminReportService reportService;
	@Autowired ReviewModerationService moderationService;
	@Autowired OperationStatsService statsService;

	/** 일반 회원·업체는 대상이 실제로 있어도 403, 로그인하지 않으면 401이고 아무것도 바뀌지 않는다. */
	@Test
	void onlyAdminReachesOperationApis() throws Exception {
		Completed done = completedWith(partnerA);
		long reviewId = written(done, 1);
		long reportId = reported(partnerA, reviewReport(reviewId));
		long requestId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM quote_request", Long.class);
		List<String> reads = List.of("/api/admin/quote-requests", "/api/admin/quote-requests/" + requestId,
			"/api/admin/quote-offers", "/api/admin/matches", "/api/admin/matches/" + done.matchId(), REPORTS,
			REPORTS + "/" + reportId, "/api/admin/operation-stats", "/api/admin/operation-stats/companies");
		for (String path : reads) {
			read(admin, path).andExpect(status().isOk());
			for (AppUser user : List.of(owner, partnerA)) {
				read(user, path).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_ADMIN_403"));
			}
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
		}
		String hide = "/api/admin/reviews/" + reviewId + "/hide";
		for (AppUser user : List.of(owner, partnerA)) {
			handle(user, reportId, "RESOLVED", "권한 없음").andExpect(status().isForbidden());
			mockMvc.perform(json(post(hide), user, "{\"reason\":\"권한 없음\"}")).andExpect(status().isForbidden());
		}
		for (String path : List.of(hide, REPORTS + "/" + reportId + "/handle", "/api/reports")) {
			mockMvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized());
		}
		assertThat(count("SELECT COUNT(*) FROM admin_audit_log")).isZero();
		assertThat(count("SELECT COUNT(*) FROM company_review WHERE hidden_at IS NULL")).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM service_report WHERE status = 'RECEIVED'")).isEqualTo(1);
	}

	/** 경로 설정과 별개로 유스케이스도 관리자 역할을 확인한다. */
	@Test
	void servicesCheckAdminRoleThemselves() {
		Long user = owner.getId();
		AdminPeriod all = AdminPeriod.of(null, null);
		AdminQuoteFilter filter = AdminQuoteFilter.of(null, null, all);
		for (ThrowingCallable call : List.<ThrowingCallable>of(
			() -> quoteService.requests(user, null, filter, 0, 20), () -> quoteService.request(user, 1L),
			() -> quoteService.offers(user, null, filter, 0, 20),
			() -> matchService.list(user, List.of(), AdminMatchBasis.SELECTED, filter, 0, 20), () -> matchService.get(user, 1L),
			() -> reportService.list(user, new AdminReportService.Filter(null, null, null, AdminReportBasis.RECEIVED, all), 0, 20),
			() -> reportService.get(user, 1L), () -> reportService.handle(user, 1L, ReportStatus.RESOLVED, "사유"),
			() -> moderationService.hide(user, 1L, "사유"), () -> statsService.overview(user, null, null),
			() -> statsService.companies(user, null, null, null, 0, 20))) {
			assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ADMIN_ROLE_REQUIRED));
		}
	}

	/** 현황 조회 → 신고 확인 → 리뷰 숨김 → 신고 처리 → 공개 화면·평점 → 통계·감사 로그 */
	@Test
	void adminHandlesReportedReviewEndToEnd() throws Exception {
		Completed done = completedWith(partnerA);
		long reviewId = written(done, 1);
		written(completedWith(partnerA), 4);
		long reportId = reported(partnerA, reviewReport(reviewId));

		expectTotal("/api/admin/quote-requests?status=MATCHED", 2);
		expectTotal("/api/admin/matches?state=COMPLETED", 2);
		read(admin, REPORTS + "/" + reportId).andExpect(jsonPath("$.data.status").value("RECEIVED"))
			.andExpect(jsonPath("$.data.review.id").value(reviewId));
		mockMvc.perform(json(post("/api/admin/reviews/" + reviewId + "/hide"), admin, "{\"reason\":\"욕설\"}"))
			.andExpect(status().isOk());
		handle(admin, reportId, "RESOLVED", "리뷰를 숨김").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.review.hiddenReason").value("욕설"));

		String profile = "/api/partner-companies/" + companyId(partnerA);
		read(owner, profile).andExpect(jsonPath("$.data.rating").value(4.0)).andExpect(jsonPath("$.data.reviewCount").value(1));
		read(owner, profile + "/reviews").andExpect(jsonPath("$.data.totalElements").value(1));
		read(admin, "/api/admin/operation-stats").andExpect(jsonPath("$.data.counts.matchesCompleted").value(2))
			.andExpect(jsonPath("$.data.counts.reportsHandled").value(1)).andExpect(jsonPath("$.data.openReports").value(0));
		read(admin, "/api/admin/audit-logs?targetType=REVIEW&targetId=" + reviewId)
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].action").value("REVIEW_HIDE"));
		expectTotal("/api/admin/audit-logs", 2);
	}
}
