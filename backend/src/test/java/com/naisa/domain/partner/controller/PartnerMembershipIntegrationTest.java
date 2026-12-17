package com.naisa.domain.partner.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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
import org.springframework.mock.web.MockCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.global.security.AuthCookieService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PartnerMembershipIntegrationTest {

	@Autowired MockMvc mockMvc;
	@Autowired AppUserRepository userRepository;
	@Autowired TokenService tokenService;
	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired ObjectMapper objectMapper;

	private static final String APPLICATION = "/api/partner-applications/me";
	private static final String ADMIN = "/api/admin/partner-applications";
	private static final String PARTNER = "/api/partner/me";

	private AppUser applicant;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		applicant = completedUser("신청자");
		admin = completedUser("관리자");
		jdbcTemplate.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", admin.getId());
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void roleIsCheckedAgainstCurrentDatabaseValueOnEveryRequest() throws Exception {
		String token = tokenService.issue(applicant.getId()).accessToken();
		mockMvc.perform(bearer(get("/api/users/me"), token))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("USER"));
		mockMvc.perform(bearer(get("/api/admin/partner-applications"), token))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_ADMIN_403"));
		mockMvc.perform(bearer(get("/api/partner/me"), token))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_PARTNER_403"));

		// 같은 토큰이어도 DB 역할이 바뀌면 다음 요청부터 반영된다.
		jdbcTemplate.update("UPDATE app_user SET role = 'PARTNER' WHERE id = ?", applicant.getId());
		mockMvc.perform(bearer(get("/api/admin/partner-applications"), token))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_ADMIN_403"));
		mockMvc.perform(bearer(get("/api/users/me"), token)).andExpect(jsonPath("$.data.role").value("PARTNER"));
	}

	@Test
	void unauthenticatedRequestsAreRejectedBeforeRoleCheck() throws Exception {
		mockMvc.perform(get("/api/admin/partner-applications")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/partner/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void applicationStartIsIdempotentAndSingleUnderConcurrency() throws Exception {
		String token = tokenOf(applicant);
		mockMvc.perform(bearer(get(APPLICATION), token)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data").doesNotExist());

		int threads = 4;
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		CyclicBarrier barrier = new CyclicBarrier(threads);
		try {
			List<Future<Integer>> futures = new ArrayList<>();
			for (int index = 0; index < threads; index++) {
				futures.add(executor.submit(() -> {
					barrier.await(10, TimeUnit.SECONDS);
					return startApplication(token, "튼튼이사").andReturn().getResponse().getStatus();
				}));
			}
			for (Future<Integer> future : futures) {
				assertThat(future.get(20, TimeUnit.SECONDS)).isEqualTo(200);
			}
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(count("SELECT COUNT(*) FROM moving_company WHERE manager_id = ?", applicant.getId())).isEqualTo(1);

		// 다시 시작해도 기존 신청을 그대로 돌려주고, 요청에 역할/상태를 넣어도 무시된다.
		mockMvc.perform(bearer(post(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"companyName\":\"다른 이름\",\"approvalStatus\":\"APPROVED\",\"role\":\"ADMIN\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("튼튼이사"))
			.andExpect(jsonPath("$.data.approvalStatus").value("DRAFT"))
			.andExpect(jsonPath("$.data.editable").value(true))
			.andExpect(jsonPath("$.data.missing.length()").value(2));
		mockMvc.perform(bearer(get("/api/users/me"), token)).andExpect(jsonPath("$.data.role").value("USER"));
	}

	@Test
	void adminCannotApplyAsPartner() throws Exception {
		startApplication(tokenOf(admin), "관리자 업체").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTNER_ROLE_409"));
	}

	@Test
	void businessInfoIsValidatedNormalizedAndUniquePerBusinessNumber() throws Exception {
		String token = tokenOf(applicant);
		startApplication(token, "튼튼이사");
		saveBusinessInfo(token, "124-81-00998").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.businessNumber").value("1248100998"))
			.andExpect(jsonPath("$.data.phone").value("010-1234-5678"))
			.andExpect(jsonPath("$.data.missing.length()").value(1))
			.andExpect(jsonPath("$.data.missing[0]").value("BUSINESS_REGISTRATION"));
		saveBusinessInfo(token, "124-81-00997").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));

		AppUser other = completedUser("다른업체");
		String otherToken = tokenOf(other);
		startApplication(otherToken, "다른이사");
		saveBusinessInfo(otherToken, "1248100998").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTNER_BN_409"));
		saveBusinessInfo(otherToken, "220-81-62517").andExpect(status().isOk());
	}

	@Test
	void businessInfoRequiresStartedApplication() throws Exception {
		saveBusinessInfo(tokenOf(applicant), "124-81-00998").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PARTNER_404"));
	}

	static final byte[] PDF = "%PDF-1.7\n증빙\n%%EOF".getBytes(java.nio.charset.StandardCharsets.UTF_8);

	@Test
	void documentsArePrivateValidatedAndFailedUploadKeepsExistingLinks() throws Exception {
		String token = tokenOf(applicant);
		startApplication(token, "튼튼이사");
		long documentId = data(uploadDocument(token, "BUSINESS_REGISTRATION", "../../사업자등록증.pdf", PDF)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.documents[0].originalName").value("사업자등록증.pdf"))
			.andExpect(jsonPath("$.data.documents[0].mimeType").value("application/pdf"))
			.andExpect(jsonPath("$.data.documents[0].objectKey").doesNotExist()))
			.get("documents").get(0).get("id").asLong();

		byte[] downloaded = mockMvc.perform(bearer(get(APPLICATION + "/documents/" + documentId), token))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andReturn().getResponse().getContentAsByteArray();
		assertThat(downloaded).isEqualTo(PDF);

		// 다른 회원은 자기 신청이 있어도 이 문서를 받을 수 없다.
		AppUser other = completedUser("다른업체");
		String otherToken = tokenOf(other);
		startApplication(otherToken, "다른이사");
		mockMvc.perform(bearer(get(APPLICATION + "/documents/" + documentId), otherToken))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("PARTNER_DOC_404"));
		mockMvc.perform(bearer(delete(APPLICATION + "/documents/" + documentId), otherToken).with(csrf()))
			.andExpect(status().isNotFound());

		uploadDocument(token, "OTHER", "memo.txt", "plain text".getBytes()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PARTNER_DOC_400"));
		uploadDocument(token, "UNKNOWN", "a.pdf", PDF).andExpect(status().isBadRequest());
		for (int index = 0; index < 4; index++) {
			uploadDocument(token, "OTHER", "추가" + index + ".pdf", PDF).andExpect(status().isOk());
		}
		int files = count("SELECT COUNT(*) FROM file_asset");
		uploadDocument(token, "OTHER", "초과.pdf", PDF).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTNER_DOC_409"));
		assertThat(count("SELECT COUNT(*) FROM file_asset")).isEqualTo(files);
		assertThat(count("SELECT COUNT(*) FROM partner_document WHERE deleted_at IS NULL")).isEqualTo(5);

		mockMvc.perform(bearer(delete(APPLICATION + "/documents/" + documentId), token).with(csrf()))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.documents.length()").value(4))
			.andExpect(jsonPath("$.data.missing[1]").value("BUSINESS_REGISTRATION"));
	}

	@Test
	void reviewFlowRejectsWithReasonAndAllowsResubmission() throws Exception {
		String token = tokenOf(applicant);
		startApplication(token, "튼튼이사");
		submit(token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("PARTNER_SUBMIT_400"));
		long companyId = readyApplication(token, "124-81-00998");
		submit(token).andExpect(status().isOk()).andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		saveBusinessInfo(token, "124-81-00998").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTNER_409"));
		uploadDocument(token, "OTHER", "x.pdf", PDF).andExpect(status().isConflict());

		String adminToken = tokenOf(admin);
		mockMvc.perform(bearer(get(ADMIN + "?status=PENDING"), adminToken)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(companyId));
		mockMvc.perform(bearer(post(ADMIN + "/" + companyId + "/approve"), token).with(csrf()))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_ADMIN_403"));
		reject(adminToken, companyId, "  ").andExpect(status().isBadRequest());
		reject(adminToken, companyId, "사업자등록증이 흐립니다").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.approvalStatus").value("REJECTED"));

		mockMvc.perform(bearer(get(APPLICATION), token))
			.andExpect(jsonPath("$.data.approvalStatus").value("REJECTED"))
			.andExpect(jsonPath("$.data.rejectionReason").value("사업자등록증이 흐립니다"))
			.andExpect(jsonPath("$.data.resubmittable").value(true))
			.andExpect(jsonPath("$.data.editable").value(true));
		approve(adminToken, companyId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTNER_REVIEW_409"));

		uploadDocument(token, "BUSINESS_REGISTRATION", "선명한등록증.pdf", PDF).andExpect(status().isOk());
		submit(token).andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		submit(token).andExpect(status().isOk()).andExpect(jsonPath("$.data.approvalStatus").value("PENDING"));
		assertThat(count("SELECT COUNT(*) FROM moving_company")).isEqualTo(1);
	}

	@Test
	void concurrentApproveAndRejectLeaveOneConsistentDecision() throws Exception {
		String token = tokenOf(applicant);
		long companyId = readyApplication(token, "124-81-00998");
		submit(token);
		String adminToken = tokenOf(admin);

		ExecutorService executor = Executors.newFixedThreadPool(3);
		CyclicBarrier barrier = new CyclicBarrier(3);
		try {
			List<Future<Integer>> futures = List.of(
				executor.submit(() -> { barrier.await(10, TimeUnit.SECONDS); return httpStatus(approve(adminToken, companyId)); }),
				executor.submit(() -> { barrier.await(10, TimeUnit.SECONDS); return httpStatus(approve(adminToken, companyId)); }),
				executor.submit(() -> { barrier.await(10, TimeUnit.SECONDS); return httpStatus(reject(adminToken, companyId, "중복")); }));
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> future : futures) statuses.add(future.get(20, TimeUnit.SECONDS));
			String decided = jdbcTemplate.queryForObject("SELECT approval_status FROM moving_company WHERE id = ?",
				String.class, companyId);
			String role = jdbcTemplate.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class,
				applicant.getId());
			if ("APPROVED".equals(decided)) {
				assertThat(statuses).containsExactlyInAnyOrder(200, 200, 409);
				assertThat(role).isEqualTo("PARTNER");
			}
			else {
				assertThat(decided).isEqualTo("REJECTED");
				assertThat(statuses).containsExactlyInAnyOrder(409, 409, 200);
				assertThat(role).isEqualTo("USER");
			}
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void approvalGrantsPartnerRoleVisibleAfterTokenRefresh() throws Exception {
		TokenService.TokenPair before = tokenService.issue(applicant.getId());
		long companyId = readyApplication(before.accessToken(), "124-81-00998");
		submit(before.accessToken());
		mockMvc.perform(bearer(get("/api/partner/me"), before.accessToken()))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_PARTNER_403"));

		approve(tokenOf(admin), companyId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));
		approve(tokenOf(admin), companyId).andExpect(status().isOk());

		// 화면의 갱신 흐름: Refresh Token으로 새 Access Token을 받고 /me로 최신 역할을 확인한다.
		String refreshed = data(mockMvc.perform(post("/api/auth/refresh").with(csrf())
				.cookie(new MockCookie(AuthCookieService.REFRESH_COOKIE, before.refreshToken())))
			.andExpect(status().isOk())).get("accessToken").asString();
		mockMvc.perform(bearer(get("/api/users/me"), refreshed)).andExpect(jsonPath("$.data.role").value("PARTNER"));
		assertThat(httpStatus(mockMvc.perform(bearer(get("/api/partner/me"), refreshed)))).isNotEqualTo(403);
		mockMvc.perform(bearer(get(ADMIN), refreshed)).andExpect(status().isForbidden());
	}

	@Test
	void partnerReadsAndEditsOnlyOwnProfile() throws Exception {
		String token = approvedPartner(applicant, "124-81-00998");
		String otherToken = approvedPartner(completedUser("다른업체"), "220-81-62517");
		mockMvc.perform(bearer(get(PARTNER), token)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.businessNumber").value("1248100998"))
			.andExpect(jsonPath("$.data.editable").value(true));
		mockMvc.perform(bearer(put(PARTNER + "/profile"), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"name":"튼튼이사 강남점","representativeName":"김대표","phone":"02-555-1234",
					 "businessAddress":"서울시 강남구 2","introduction":"새 소개","businessNumber":"2208162517",
					 "approvalStatus":"PENDING","serviceStatus":"ACTIVE"}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("튼튼이사 강남점"))
			.andExpect(jsonPath("$.data.phone").value("02-555-1234"))
			.andExpect(jsonPath("$.data.businessNumber").value("1248100998"))
			.andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));
		mockMvc.perform(bearer(get(PARTNER), otherToken))
			.andExpect(jsonPath("$.data.name").value("튼튼이사"))
			.andExpect(jsonPath("$.data.businessNumber").value("2208162517"));
	}

	@Test
	void regionsAreValidatedAndReplaced() throws Exception {
		String token = approvedPartner(applicant, "124-81-00998");
		mockMvc.perform(bearer(get("/api/partner-options"), token)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.regions.length()").value(17))
			.andExpect(jsonPath("$.data.regions[0].code").value("SEOUL"));
		putJson(token, PARTNER + "/regions", "{\"regions\":[\"SEOUL\",\"GYEONGGI\",\"SEOUL\"]}")
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.regions.length()").value(2));
		putJson(token, PARTNER + "/regions", "{\"regions\":[\"MARS\"]}").andExpect(status().isBadRequest());
		mockMvc.perform(bearer(get(PARTNER), token))
			.andExpect(jsonPath("$.data.regions[0]").value("GYEONGGI"))
			.andExpect(jsonPath("$.data.regions[1]").value("SEOUL"));
	}

	@Test
	void servicesAreValidatedPerCategory() throws Exception {
		String token = approvedPartner(applicant, "124-81-00998");
		putJson(token, PARTNER + "/services", "{\"moveTypes\":[\"HOME\",\"OFFICE\"],\"serviceOptions\":[\"FULL_PACKING\",\"CLEANING\"]}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.moveTypes.length()").value(2))
			.andExpect(jsonPath("$.data.serviceOptions.length()").value(2));
		putJson(token, PARTNER + "/services", "{\"moveTypes\":[\"FULL_PACKING\"],\"serviceOptions\":[]}")
			.andExpect(status().isBadRequest());
		putJson(token, PARTNER + "/services", "{\"moveTypes\":[]}").andExpect(status().isBadRequest());
		mockMvc.perform(bearer(get(PARTNER), token))
			.andExpect(jsonPath("$.data.moveTypes[0]").value("HOME"))
			.andExpect(jsonPath("$.data.serviceOptions[1]").value("FULL_PACKING"));
		mockMvc.perform(bearer(get("/api/partner-options"), token))
			.andExpect(jsonPath("$.data.moveTypes.length()").value(5))
			.andExpect(jsonPath("$.data.serviceOptions.length()").value(8));
	}

	@Test
	void businessAndServiceStatusesAreSeparateFromApproval() throws Exception {
		String token = approvedPartner(applicant, "124-81-00998");
		long companyId = data(mockMvc.perform(bearer(get(PARTNER), token))).get("id").asLong();
		patchJson(token, PARTNER + "/business-status", "{\"status\":\"PAUSED\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.businessStatus").value("PAUSED"))
			.andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));

		String adminToken = tokenOf(admin);
		String statusPath = "/api/admin/partners/" + companyId + "/service-status";
		patchJson(token, statusPath, "{\"status\":\"ACTIVE\"}").andExpect(status().isForbidden());
		patchJson(adminToken, statusPath, "{\"status\":\"SUSPENDED\"}").andExpect(status().isBadRequest());
		patchJson(adminToken, statusPath, "{\"status\":\"SUSPENDED\",\"reason\":\"민원 확인 중\"}")
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.serviceStatus").value("SUSPENDED"));

		mockMvc.perform(bearer(get(PARTNER), token)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.editable").value(false))
			.andExpect(jsonPath("$.data.serviceStatusReason").value("민원 확인 중"))
			.andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"))
			.andExpect(jsonPath("$.data.businessStatus").value("PAUSED"));
		patchJson(token, PARTNER + "/business-status", "{\"status\":\"OPEN\"}").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
		putJson(token, PARTNER + "/regions", "{\"regions\":[\"SEOUL\"]}").andExpect(status().isForbidden());
		mockMvc.perform(bearer(get("/api/users/me"), token)).andExpect(jsonPath("$.data.role").value("PARTNER"));

		patchJson(adminToken, statusPath, "{\"status\":\"ACTIVE\"}").andExpect(status().isOk());
		patchJson(token, PARTNER + "/business-status", "{\"status\":\"OPEN\"}").andExpect(status().isOk());
	}

	private ResultActions patchJson(String token, String path, String body) throws Exception {
		return mockMvc.perform(bearer(patch(path), token).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions putJson(String token, String path, String body) throws Exception {
		return mockMvc.perform(bearer(put(path), token).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	/** 신청·제출·관리자 승인까지 마친 업체 회원의 Access Token */
	private String approvedPartner(AppUser user, String businessNumber) throws Exception {
		String token = tokenOf(user);
		long companyId = readyApplication(token, businessNumber);
		submit(token).andExpect(status().isOk());
		approve(tokenOf(admin), companyId).andExpect(status().isOk());
		return token;
	}

	/** 시작·사업자 정보·사업자등록증까지 마친 신청의 ID. 제출은 하지 않는다. */
	private long readyApplication(String token, String businessNumber) throws Exception {
		startApplication(token, "튼튼이사");
		saveBusinessInfo(token, businessNumber).andExpect(status().isOk());
		return data(uploadDocument(token, "BUSINESS_REGISTRATION", "등록증.pdf", PDF).andExpect(status().isOk()))
			.get("id").asLong();
	}

	private ResultActions submit(String token) throws Exception {
		return mockMvc.perform(bearer(post(APPLICATION + "/submit"), token).with(csrf()));
	}

	private ResultActions approve(String adminToken, long companyId) throws Exception {
		return mockMvc.perform(bearer(post(ADMIN + "/" + companyId + "/approve"), adminToken).with(csrf()));
	}

	private ResultActions reject(String adminToken, long companyId, String reason) throws Exception {
		return mockMvc.perform(bearer(post(ADMIN + "/" + companyId + "/reject"), adminToken).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}"));
	}

	private static int httpStatus(ResultActions result) {
		return result.andReturn().getResponse().getStatus();
	}

	private ResultActions uploadDocument(String token, String type, String fileName, byte[] content) throws Exception {
		return mockMvc.perform(bearer(post(APPLICATION + "/documents"), token).with(csrf())
			.param("type", type).param("fileName", fileName)
			.contentType(MediaType.APPLICATION_OCTET_STREAM).content(content));
	}

	private JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	private ResultActions saveBusinessInfo(String token, String businessNumber) throws Exception {
		return mockMvc.perform(bearer(put(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"name":"튼튼이사","businessNumber":"%s","representativeName":"김대표",
				 "phone":"01012345678","businessAddress":"서울시 강남구 테헤란로 1","introduction":"꼼꼼한 포장이사"}
				""".formatted(businessNumber)));
	}

	private ResultActions startApplication(String token, String name) throws Exception {
		return mockMvc.perform(bearer(post(APPLICATION), token).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"companyName\":\"" + name + "\"}"));
	}

	private String tokenOf(AppUser user) {
		return tokenService.issue(user.getId()).accessToken();
	}

	private int count(String sql, Object... args) {
		return jdbcTemplate.queryForObject(sql, Integer.class, args);
	}

	private MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	private void cleanDatabase() {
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
