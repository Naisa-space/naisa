package com.naisa.domain.quote.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

import com.naisa.domain.user.domain.AppUser;

/** 관리자 운영 테스트의 공통 동작. 데이터는 실제 사용자 API로 만든다. */
abstract class AdminOperationTestSupport extends ReviewTestSupport {

	static final String REPORTS = "/api/admin/reports";

	AppUser admin;

	@BeforeEach
	void setUpAdmin() {
		admin = completedUser("관리자");
		jdbcTemplate.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", admin.getId());
	}

	/** 관리자 목록의 전체 건수 */
	void expectTotal(String path, int total) throws Exception {
		read(admin, path).andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(total));
	}

	ResultActions report(AppUser user, String body) throws Exception {
		return mockMvc.perform(json(post("/api/reports"), user, body));
	}

	long reported(AppUser user, String body) throws Exception {
		return data(report(user, body).andExpect(status().isOk())).get("id").asLong();
	}

	String companyReport(AppUser partner) {
		return "{\"targetType\":\"COMPANY\",\"targetId\":" + companyId(partner)
			+ ",\"reason\":\"FRAUD\",\"detail\":\"현장에서 추가금을 요구했어요\"}";
	}

	String reviewReport(long reviewId) {
		return "{\"targetType\":\"REVIEW\",\"targetId\":" + reviewId + ",\"reason\":\"ABUSE\"}";
	}

	ResultActions handle(AppUser user, long reportId, String result, String reason) throws Exception {
		return mockMvc.perform(json(post(REPORTS + "/" + reportId + "/handle"), user,
			"{\"result\":\"" + result + "\",\"reason\":\"" + reason + "\"}"));
	}

	/** 저장된 시각 열을 UTC로 바꾼다. 기간 경계를 확인할 때 쓴다. */
	void setTime(String table, String column, long id, String utc) {
		jdbcTemplate.update("UPDATE " + table + " SET " + column + " = ? WHERE id = ?",
			Timestamp.valueOf(LocalDateTime.parse(utc)), id);
	}
}
