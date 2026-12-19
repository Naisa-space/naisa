package com.naisa.domain.partner.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.partner.service.PartnerReviewService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.global.exception.BusinessException;

/** 14단계 관리자 페이지 API. 13단계 신청·승인 흐름을 실제 HTTP·JWT로 거친다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminPartnerIntegrationTest {

	static final String APPLICATION = "/api/partner-applications/me";
	static final String ADMIN = "/api/admin/partner-applications";
	static final byte[] PDF = "%PDF-1.7\n증빙\n%%EOF".getBytes(StandardCharsets.UTF_8);

	@Autowired MockMvc mockMvc;
	@Autowired AppUserRepository userRepository;
	@Autowired TokenService tokenService;
	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired ObjectMapper objectMapper;
	@Autowired PartnerReviewService reviewService;

	AppUser applicant;
	AppUser admin;
	String adminToken;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		applicant = completedUser("신청자");
		admin = completedUser("관리자");
		jdbcTemplate.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", admin.getId());
		adminToken = tokenOf(admin);
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void dashboardCountsAndAdminRoleIsCheckedInServiceToo() throws Exception {
		submittedApplication(applicant, "124-81-00998");
		mockMvc.perform(bearer(get("/api/admin/dashboard"), adminToken)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pendingApplications").value(1))
			.andExpect(jsonPath("$.data.activePartners").value(0));
		mockMvc.perform(bearer(get("/api/admin/dashboard"), tokenOf(applicant)))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_ADMIN_403"));
		// 경로 설정과 별개로 유스케이스도 관리자 역할을 확인한다.
		assertThatThrownBy(() -> reviewService.dashboard(applicant.getId()))
			.isInstanceOf(BusinessException.class).hasMessageContaining("관리자");
		// 워크스페이스 역할(OWNER)은 서비스 역할과 무관하다.
		assertThat(jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
			applicant.getId())).isEqualTo("USER");
	}

	@Test
	void listFiltersByStatusSearchesAndPages() throws Exception {
		long first = submittedApplication(applicant, "124-81-00998");
		submittedApplication(completedUser("다른"), "220-81-62517");
		reject(first, "흐림").andExpect(status().isOk());

		mockMvc.perform(bearer(get(ADMIN).param("status", "PENDING"), adminToken))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].name").value("다른이사"));
		mockMvc.perform(bearer(get(ADMIN).param("q", "신청자"), adminToken))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].approvalStatus").value("REJECTED"));
		mockMvc.perform(bearer(get(ADMIN).param("q", "220-81"), adminToken))
			.andExpect(jsonPath("$.data.content[0].businessNumber").value("2208162517"));
		mockMvc.perform(bearer(get(ADMIN).param("size", "1").param("page", "1"), adminToken))
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1));
		mockMvc.perform(bearer(get(ADMIN).param("status", "DRAFT"), adminToken)).andExpect(status().isBadRequest());
	}

	@Test
	void detailShowsApplicantAndDocumentsOnlyToAdmin() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		long otherId = submittedApplication(completedUser("다른"), "220-81-62517");
		JsonNode detail = data(mockMvc.perform(bearer(get(ADMIN + "/" + companyId), adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.applicant.email").value("신청자@example.com"))
			.andExpect(jsonPath("$.data.application.businessNumber").value("1248100998"))
			.andExpect(jsonPath("$.data.application.documents[0].objectKey").doesNotExist()));
		long documentId = detail.get("application").get("documents").get(0).get("id").asLong();

		byte[] file = mockMvc.perform(bearer(get(ADMIN + "/" + companyId + "/documents/" + documentId), adminToken))
			.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
		assertThat(file).isEqualTo(PDF);
		// 다른 업체 경로로는 이 문서를 찾을 수 없다.
		mockMvc.perform(bearer(get(ADMIN + "/" + otherId + "/documents/" + documentId), adminToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(bearer(get(ADMIN + "/" + companyId + "/documents/" + documentId), tokenOf(applicant)))
			.andExpect(status().isForbidden());
	}

	@Test
	void approvalGrantsPartnerOnceAndRecordsHistory() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		approve(companyId).andExpect(status().isOk()).andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));
		approve(companyId).andExpect(status().isOk());
		assertThat(jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
			applicant.getId())).isEqualTo("PARTNER");
		assertThat(count("SELECT COUNT(*) FROM partner_review_event WHERE company_id = ? AND event_type = 'APPROVED'",
			companyId)).isEqualTo(1);
		mockMvc.perform(bearer(get(ADMIN + "/" + companyId), adminToken))
			.andExpect(jsonPath("$.data.history[-1].eventType").value("APPROVED"))
			.andExpect(jsonPath("$.data.history[-1].actorId").value(admin.getId()));
		mockMvc.perform(bearer(get("/api/partner/me"), tokenOf(applicant))).andExpect(status().isOk());
	}

	@Test
	void rejectionStoresReasonOnceAndKeepsRoleUser() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		reject(companyId, " ").andExpect(status().isBadRequest());
		reject(companyId, "사업자등록증이 흐립니다").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rejectionReason").value("사업자등록증이 흐립니다"));
		reject(companyId, "다른 사유").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rejectionReason").value("사업자등록증이 흐립니다"));
		approve(companyId).andExpect(status().isConflict());
		assertThat(count("SELECT COUNT(*) FROM partner_review_event WHERE company_id = ? AND event_type = 'REJECTED'",
			companyId)).isEqualTo(1);
		assertThat(jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
			applicant.getId())).isEqualTo("USER");
	}

	@Test
	void rejectedApplicantFixesAndResubmitsKeepingHistory() throws Exception {
		String token = tokenOf(applicant);
		long companyId = submittedApplication(applicant, "124-81-00998");
		reject(companyId, "대표자명이 등록증과 다릅니다").andExpect(status().isOk());

		mockMvc.perform(bearer(get(APPLICATION), token))
			.andExpect(jsonPath("$.data.resubmittable").value(true))
			.andExpect(jsonPath("$.data.reviewHistory[1].type").value("REJECTED"))
			.andExpect(jsonPath("$.data.reviewHistory[1].reason").value("대표자명이 등록증과 다릅니다"))
			.andExpect(jsonPath("$.data.reviewHistory[1].actorId").doesNotExist());
		mockMvc.perform(bearer(put(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"name":"신청자이사","businessNumber":"124-81-00998","representativeName":"박대표",
				 "phone":"010-1234-5678","businessAddress":"서울시 강남구 1"}
				""")).andExpect(status().isOk());
		submit(token).andExpect(status().isOk()).andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		assertThat(count("SELECT COUNT(*) FROM moving_company")).isEqualTo(1);

		approve(companyId).andExpect(status().isOk());
		mockMvc.perform(bearer(get(APPLICATION), token))
			.andExpect(jsonPath("$.data.representativeName").value("박대표"))
			.andExpect(jsonPath("$.data.reviewHistory.length()").value(4))
			.andExpect(jsonPath("$.data.reviewHistory[0].type").value("SUBMITTED"))
			.andExpect(jsonPath("$.data.reviewHistory[2].type").value("SUBMITTED"))
			.andExpect(jsonPath("$.data.reviewHistory[3].type").value("APPROVED"));
	}

	@Test
	void suspensionBlocksTokensIssuedBeforeAndResumeRestoresAccess() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		approve(companyId).andExpect(status().isOk());
		String issuedBeforeSuspension = tokenOf(applicant);
		mockMvc.perform(bearer(put("/api/partner/me/regions"), issuedBeforeSuspension).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"regions\":[\"SEOUL\"]}")).andExpect(status().isOk());

		serviceStatus(companyId, "{\"status\":\"SUSPENDED\",\"reason\":\"허위 광고 신고\"}").andExpect(status().isOk());
		serviceStatus(companyId, "{\"status\":\"SUSPENDED\",\"reason\":\"다른 사유\"}")
			.andExpect(jsonPath("$.data.serviceStatusReason").value("허위 광고 신고"));
		mockMvc.perform(bearer(put("/api/partner/me/regions"), issuedBeforeSuspension).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"regions\":[\"BUSAN\"]}"))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
		mockMvc.perform(bearer(get("/api/partner-options"), issuedBeforeSuspension)).andExpect(status().isOk());
		mockMvc.perform(bearer(get("/api/partner/me"), issuedBeforeSuspension)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.serviceStatus").value("SUSPENDED"))
			.andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"))
			.andExpect(jsonPath("$.data.regions[0]").value("SEOUL"));
		assertThat(jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
			applicant.getId())).isEqualTo("PARTNER");

		mockMvc.perform(bearer(get("/api/admin/partners").param("serviceStatus", "SUSPENDED"), adminToken))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].serviceStatusReason").value("허위 광고 신고"));
		mockMvc.perform(bearer(get("/api/admin/partners"), tokenOf(applicant))).andExpect(status().isForbidden());

		serviceStatus(companyId, "{\"status\":\"ACTIVE\"}").andExpect(status().isOk());
		mockMvc.perform(bearer(put("/api/partner/me/regions"), issuedBeforeSuspension).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"regions\":[\"BUSAN\"]}")).andExpect(status().isOk());
	}

	@Test
	void auditLogRecordsEachRealChangeWithoutSensitiveData() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		reject(companyId, "흐림").andExpect(status().isOk());
		reject(companyId, "흐림").andExpect(status().isOk());
		submit(tokenOf(applicant)).andExpect(status().isOk());
		approve(companyId).andExpect(status().isOk());
		approve(companyId).andExpect(status().isOk());
		serviceStatus(companyId, "{\"status\":\"SUSPENDED\",\"reason\":\"신고\"}").andExpect(status().isOk());
		serviceStatus(companyId, "{\"status\":\"SUSPENDED\",\"reason\":\"신고\"}").andExpect(status().isOk());
		serviceStatus(companyId, "{\"status\":\"ACTIVE\"}").andExpect(status().isOk());

		String body = mockMvc.perform(bearer(get("/api/admin/audit-logs")
				.param("targetType", "PARTNER_COMPANY").param("targetId", String.valueOf(companyId)), adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(4))
			.andExpect(jsonPath("$.data.content[0].action").value("PARTNER_RESUME"))
			.andExpect(jsonPath("$.data.content[1].action").value("PARTNER_SUSPEND"))
			.andExpect(jsonPath("$.data.content[1].beforeState").value("ACTIVE"))
			.andExpect(jsonPath("$.data.content[1].reason").value("신고"))
			.andExpect(jsonPath("$.data.content[2].action").value("PARTNER_APPROVE"))
			.andExpect(jsonPath("$.data.content[2].beforeRole").value("USER"))
			.andExpect(jsonPath("$.data.content[2].afterRole").value("PARTNER"))
			.andExpect(jsonPath("$.data.content[2].adminId").value(admin.getId()))
			.andExpect(jsonPath("$.data.content[3].action").value("PARTNER_REJECT"))
			.andExpect(jsonPath("$.data.content[3].targetUserId").value(applicant.getId()))
			.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("partner-documents", "%PDF", "Bearer", "token");
		mockMvc.perform(bearer(get("/api/admin/audit-logs"), tokenOf(applicant))).andExpect(status().isForbidden());
	}

	@Test
	void concurrentDecisionsLeaveOneResultWithMatchingRoleHistoryAndAudit() throws Exception {
		long companyId = submittedApplication(applicant, "124-81-00998");
		java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(3);
		java.util.concurrent.CyclicBarrier barrier = new java.util.concurrent.CyclicBarrier(3);
		try {
			java.util.List<java.util.concurrent.Callable<Integer>> calls = java.util.List.of(
				() -> { barrier.await(); return approve(companyId).andReturn().getResponse().getStatus(); },
				() -> { barrier.await(); return approve(companyId).andReturn().getResponse().getStatus(); },
				() -> { barrier.await(); return reject(companyId, "동시").andReturn().getResponse().getStatus(); });
			java.util.List<Integer> statuses = new java.util.ArrayList<>();
			for (java.util.concurrent.Future<Integer> future : executor.invokeAll(calls)) statuses.add(future.get());
			String decided = jdbcTemplate.queryForObject("SELECT approval_status FROM moving_company WHERE id = ?",
				String.class, companyId);
			String role = jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
				applicant.getId());
			assertThat(role).isEqualTo("APPROVED".equals(decided) ? "PARTNER" : "USER");
			assertThat(statuses).containsExactlyInAnyOrderElementsOf("APPROVED".equals(decided)
				? java.util.List.of(200, 200, 409) : java.util.List.of(409, 409, 200));
			assertThat(count("SELECT COUNT(*) FROM partner_review_event WHERE company_id = ? AND event_type <> 'SUBMITTED'",
				companyId)).isEqualTo(1);
			assertThat(count("SELECT COUNT(*) FROM admin_audit_log WHERE target_id = ?", companyId)).isEqualTo(1);
		}
		finally {
			executor.shutdownNow();
		}
	}

	/** 시작·사업자 정보·사업자등록증·제출까지 마친 신청의 업체 ID */
	long submittedApplication(AppUser user, String businessNumber) throws Exception {
		String token = tokenOf(user);
		mockMvc.perform(bearer(post(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"companyName\":\"" + user.getDisplayName() + "이사\"}")).andExpect(status().isOk());
		mockMvc.perform(bearer(put(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"name":"%s이사","businessNumber":"%s","representativeName":"김대표",
				 "phone":"010-1234-5678","businessAddress":"서울시 강남구 1"}
				""".formatted(user.getDisplayName(), businessNumber))).andExpect(status().isOk());
		long companyId = data(upload(token, "BUSINESS_REGISTRATION")).get("id").asLong();
		submit(token).andExpect(status().isOk());
		return companyId;
	}

	ResultActions upload(String token, String type) throws Exception {
		return mockMvc.perform(bearer(post(APPLICATION + "/documents"), token).with(csrf())
			.param("type", type).param("fileName", "등록증.pdf")
			.contentType(MediaType.APPLICATION_OCTET_STREAM).content(PDF)).andExpect(status().isOk());
	}

	ResultActions submit(String token) throws Exception {
		return mockMvc.perform(bearer(post(APPLICATION + "/submit"), token).with(csrf()));
	}

	ResultActions approve(long companyId) throws Exception {
		return mockMvc.perform(bearer(post(ADMIN + "/" + companyId + "/approve"), adminToken).with(csrf()));
	}

	ResultActions reject(long companyId, String reason) throws Exception {
		return mockMvc.perform(bearer(post(ADMIN + "/" + companyId + "/reject"), adminToken).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}"));
	}

	ResultActions serviceStatus(long companyId, String body) throws Exception {
		return mockMvc.perform(bearer(patch("/api/admin/partners/" + companyId + "/service-status"), adminToken)
			.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	String tokenOf(AppUser user) {
		return tokenService.issue(user.getId()).accessToken();
	}

	int count(String sql, Object... args) {
		return jdbcTemplate.queryForObject(sql, Integer.class, args);
	}

	MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM admin_audit_log");
		jdbcTemplate.update("DELETE FROM partner_review_event");
		jdbcTemplate.update("DELETE FROM moving_company_service");
		jdbcTemplate.update("DELETE FROM moving_company_region");
		jdbcTemplate.update("DELETE FROM partner_document");
		jdbcTemplate.update("DELETE FROM moving_company");
		jdbcTemplate.update("DELETE FROM file_asset WHERE object_key LIKE 'partner-documents/%'");
		jdbcTemplate.update("DELETE FROM auth_refresh_token");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
