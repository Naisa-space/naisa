package com.naisa.domain.quote.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;

/** 업체 견적 테스트의 공통 준비. 요청은 실제 API로 작성·게시하고 업체는 승인된 상태로 넣는다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class PartnerQuoteTestSupport {

	static final ZoneId KST = ZoneId.of("Asia/Seoul");
	/** 기본 요청: 서울 → 경기, 가정 이사 */
	static final String HOME = "HOME";

	@Autowired MockMvc mockMvc;
	@Autowired ObjectMapper objectMapper;
	@Autowired ProjectService projectService;
	@Autowired AppUserRepository userRepository;
	@Autowired WorkspaceDocumentService documentService;
	@Autowired TokenService tokenService;
	@Autowired JdbcTemplate jdbcTemplate;

	AppUser owner;
	AppUser partnerA;
	AppUser partnerB;
	Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		projectId = createProject(owner);
		partnerA = partner("가이사", List.of("SEOUL"), List.of(HOME));
		partnerB = partner("나이사", List.of("SEOUL", "BUSAN"), List.of());
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	/** 게시까지 마친 요청 ID. 이사일은 days일 뒤 */
	long publishedRequest(Long project, String fromRegion, String moveType, int days) throws Exception {
		String base = "/api/projects/" + project + "/quote-requests";
		long id = data(mockMvc.perform(json(post(base), owner, "{\"createKey\":\"" + UUID.randomUUID() + "\"}"))
			.andExpect(status().isOk())).get("id").asLong();
		mockMvc.perform(json(put(base + "/" + id), owner, """
			{"origin":{"postalCode":"06236","address":"비밀로 152","addressDetail":"1201호","regionCode":"%s"},
			 "destination":{"postalCode":"13529","address":"비밀로 166","regionCode":"GYEONGGI"},
			 "originCondition":{"floor":12,"elevator":true,"parking":"AVAILABLE"},
			 "destinationCondition":{"floor":3,"elevator":false,"parking":"LIMITED"},
			 "schedule":{"moveDate":"%s","preferredTime":"MORNING"},
			 "services":{"moveType":"%s","serviceOptions":["FULL_PACKING"]},"memo":"피아노 있음"}
			""".formatted(fromRegion, today().plusDays(days), moveType))).andExpect(status().isOk());
		mockMvc.perform(bearer(post(base + "/" + id + "/publish"), owner).with(csrf())).andExpect(status().isOk());
		return id;
	}

	long publishedRequest() throws Exception {
		return publishedRequest(projectId, "SEOUL", HOME, 10);
	}

	static final String REQUESTS = "/api/partner/quote-requests";
	static final String OFFERS = "/api/partner/quote-offers";

	/** 기본 80만 + 상세 15만 + 확정 추가 5만 = 총액 100만(base를 바꾸면 총액도 따라간다). 조건부 12만은 총액 밖 */
	static String offerBody(long base, long total, LocalDate validUntil) {
		return """
			{"baseWon":%d,"details":[{"name":"포장","amountWon":150000}],"fixedExtras":[{"name":"계단 운반","amountWon":50000}],
			 "totalWon":%d,"conditionalExtras":[{"name":"사다리차","amountWon":120000,"condition":"엘리베이터 사용 불가 시"}],
			 "includedServices":["FULL_PACKING","CLEANING"],"vehicleSize":"TON_5","vehicleCount":1,"crewCount":3,
			 "validUntilDate":"%s"}""".formatted(base, total, validUntil);
	}

	static String offerBody(long base) {
		return offerBody(base, base + 200_000, today().plusDays(5));
	}

	ResultActions submit(AppUser user, long requestId, String key, String offer) throws Exception {
		return mockMvc.perform(json(post(REQUESTS + "/" + requestId + "/offers"), user,
			"{\"submitKey\":\"" + key + "\",\"offer\":" + offer + "}"));
	}

	long submitted(AppUser user, long requestId, long base) throws Exception {
		return data(submit(user, requestId, UUID.randomUUID().toString(), offerBody(base)).andExpect(status().isOk()))
			.get("id").asLong();
	}

	ResultActions update(AppUser user, long offerId, int revision, String offer) throws Exception {
		return mockMvc.perform(json(put(OFFERS + "/" + offerId), user,
			"{\"revision\":" + revision + ",\"offer\":" + offer + "}"));
	}

	ResultActions withdraw(AppUser user, long offerId) throws Exception {
		return mockMvc.perform(json(post(OFFERS + "/" + offerId + "/withdraw"), user, "{\"reason\":\"일정이 찼습니다\"}"));
	}

	ResultActions read(AppUser user, String path) throws Exception {
		return mockMvc.perform(bearer(get(path), user));
	}

	MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, AppUser user, String body) {
		return bearer(request, user).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
	}

	MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, AppUser user) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenService.issue(user.getId()).accessToken());
	}

	JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	int count(String sql, Object... args) {
		return jdbcTemplate.queryForObject(sql, Integer.class, args);
	}

	static LocalDate today() {
		return LocalDate.now(KST);
	}

	Long companyId(AppUser manager) {
		return jdbcTemplate.queryForObject("SELECT id FROM moving_company WHERE manager_id = ?", Long.class, manager.getId());
	}

	/** 업체의 상태 열 하나를 바로 바꾼다(관리자 처리 대신). */
	void setCompany(AppUser manager, String column, String value) {
		jdbcTemplate.update("UPDATE moving_company SET " + column + " = ? WHERE manager_id = ?", value, manager.getId());
	}

	AppUser partner(String name, List<String> regions, List<String> moveTypes) {
		AppUser manager = completedUser(name);
		jdbcTemplate.update("UPDATE app_user SET role = 'PARTNER' WHERE id = ?", manager.getId());
		jdbcTemplate.update("""
			INSERT INTO moving_company (manager_id, name, business_number, phone, approval_status, created_at, updated_at)
			VALUES (?, ?, ?, '010-1234-5678', 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
			""", manager.getId(), name, String.format("%010d", manager.getId()));
		Long id = companyId(manager);
		regions.forEach(code -> jdbcTemplate.update(
			"INSERT INTO moving_company_region (company_id, region_code) VALUES (?, ?)", id, code));
		moveTypes.forEach(code -> jdbcTemplate.update(
			"INSERT INTO moving_company_service (company_id, service_code) VALUES (?, ?)", id, code));
		return manager;
	}

	Long createProject(AppUser user) {
		Long id = projectService.createProject(user.getId(), "비밀 프로젝트", LocalDate.of(2027, 3, 1),
			UUID.randomUUID().toString()).id();
		documentService.open(id, user.getId());
		jdbcTemplate.update("UPDATE workspace_document SET pages = ? WHERE project_id = ?",
			QuoteRequestIntegrationTest.PAGES, id);
		jdbcTemplate.update("""
			INSERT INTO moving_item (project_id, source_type, item_kind, name, quantity, width_mm, depth_mm, height_mm, included, created_by, created_at, updated_at)
			VALUES (?, 'MANUAL', 'FURNITURE', '3인 소파', 1, 1800, 800, 900, TRUE, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
			""", id, user.getId());
		return id;
	}

	AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	void cleanDatabase() {
		jdbcTemplate.update("UPDATE quote_request SET previous_request_id = NULL");
		for (String table : List.of("service_report", "company_review", "moving_match_event", "moving_match", "quote_offer_favorite", "quote_offer_revision", "quote_offer_cost", "quote_offer_service", "quote_offer", "quote_request_service", "quote_request", "moving_company_service",
			"moving_company_region", "partner_review_event", "admin_audit_log", "partner_document", "moving_company",
			"moving_item", "share_link", "layout_version", "edit_event", "workspace_document", "project_member",
			"move_project", "auth_refresh_token", "oauth_identity", "app_user")) {
			jdbcTemplate.update("DELETE FROM " + table);
		}
	}
}
