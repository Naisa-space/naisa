package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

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

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;

/** 15단계 사용자 이사 견적 요청. 실제 HTTP·JWT·프로젝트 권한을 거친다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QuoteRequestIntegrationTest {

	/** 거실 안 보유 소파 1개(1800×800×900), 방 밖 의자 1개 */
	static final String PAGES = """
		[{"id":"page-1","name":"집","wallpaper":"ivory","rooms":[
		   {"id":"room-living","name":"거실","width":4000,"depth":3000,"height":2400,"x":0,"z":0,"openings":[]}],
		  "furniture":[
		   {"id":"sofa-a","number":1,"kind":"sofa","name":"3인 소파","status":"OWNED","width":1800,"depth":800,"height":900,"x":1000,"z":1000,"rotation":0},
		   {"id":"chair-out","number":2,"kind":"chair","name":"의자","status":"OWNED","width":500,"depth":500,"height":800,"x":20000,"z":20000,"rotation":0}]}]
		""";

	@Autowired MockMvc mockMvc;
	@Autowired ObjectMapper objectMapper;
	@Autowired ProjectService projectService;
	@Autowired ProjectMemberRepository memberRepository;
	@Autowired AppUserRepository userRepository;
	@Autowired WorkspaceDocumentService documentService;
	@Autowired TokenService tokenService;
	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired com.naisa.domain.quote.service.QuoteSnapshotService snapshotService;

	AppUser owner;
	AppUser editor;
	AppUser viewer;
	AppUser outsider;
	Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		editor = completedUser("편집자");
		viewer = completedUser("조회자");
		outsider = completedUser("외부인");
		projectId = createProject(owner);
		memberRepository.insert(projectId, editor.getId(), ProjectRole.EDITOR);
		memberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void createIsIdempotentAndKeepsOneDraftPerProject() throws Exception {
		String key = UUID.randomUUID().toString();
		long id = data(create(owner, key).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("DRAFT"))).get("id").asLong();
		create(owner, key).andExpect(jsonPath("$.data.id").value(id));
		// 다른 키로 시작해도 작성 중 요청을 이어서 쓴다.
		create(editor, UUID.randomUUID().toString()).andExpect(jsonPath("$.data.id").value(id));
		assertThat(count("SELECT COUNT(*) FROM quote_request WHERE project_id = ?", projectId)).isEqualTo(1);

		create(viewer, UUID.randomUUID().toString()).andExpect(status().isForbidden());
		create(owner, "not-a-uuid").andExpect(status().isBadRequest());
		mockMvc.perform(bearer(get(base() + "/" + id), viewer)).andExpect(status().isOk());
		mockMvc.perform(bearer(get(base() + "/" + id), outsider)).andExpect(status().isForbidden());

		Long otherProject = createProject(outsider);
		mockMvc.perform(bearer(get("/api/projects/" + otherProject + "/quote-requests/" + id), outsider))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("QUOTE_404"));
	}

	@Test
	void draftSavesOriginAndDestinationSeparatelyWithValidation() throws Exception {
		long id = draftId(owner);
		save(editor, id, """
			{"origin":{"postalCode":"06236","address":"서울 강남구 테헤란로 152","addressDetail":" 12층 ","regionCode":"SEOUL"}}
			""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.origin.addressDetail").value("12층"))
			.andExpect(jsonPath("$.data.destination.address").doesNotExist());
		save(owner, id, """
			{"destination":{"postalCode":"13529","address":"경기 성남시 분당구 판교역로 166","regionCode":"GYEONGGI"}}
			""").andExpect(jsonPath("$.data.origin.regionCode").value("SEOUL"))
			.andExpect(jsonPath("$.data.destination.regionCode").value("GYEONGGI"));
		save(owner, id, "{\"origin\":{\"postalCode\":\"1234\"}}").andExpect(status().isBadRequest());
		save(owner, id, "{\"origin\":{\"regionCode\":\"MARS\"}}").andExpect(status().isBadRequest());
		save(viewer, id, "{\"origin\":{\"address\":\"x\"}}").andExpect(status().isForbidden());
	}

	@Test
	void scheduleRejectsPastAndFarDates() throws Exception {
		long id = draftId(owner);
		LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
		save(owner, id, "{\"schedule\":{\"moveDate\":\"" + today.plusDays(10) + "\",\"preferredTime\":\"MORNING\"}}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.schedule.moveDate").value(today.plusDays(10).toString()))
			.andExpect(jsonPath("$.data.schedule.preferredTime").value("MORNING"));
		save(owner, id, "{\"schedule\":{\"moveDate\":\"" + today.minusDays(1) + "\"}}")
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("QUOTE_SCHEDULE_400"));
		save(owner, id, "{\"schedule\":{\"moveDate\":\"" + today.plusYears(1).plusDays(1) + "\"}}")
			.andExpect(status().isBadRequest());
		save(owner, id, "{\"schedule\":{\"preferredTime\":\"MIDNIGHT\"}}").andExpect(status().isBadRequest());
	}

	@Test
	void siteConditionsAreValidatedPerSide() throws Exception {
		long id = draftId(owner);
		save(owner, id, """
			{"originCondition":{"floor":-1,"elevator":false,"parking":"LIMITED"},
			 "destinationCondition":{"floor":15,"elevator":true,"parking":"AVAILABLE"}}
			""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.originCondition.floor").value(-1))
			.andExpect(jsonPath("$.data.originCondition.parking").value("LIMITED"))
			.andExpect(jsonPath("$.data.destinationCondition.elevator").value(true));
		save(owner, id, "{\"originCondition\":{\"floor\":0}}").andExpect(status().isBadRequest());
		save(owner, id, "{\"originCondition\":{\"floor\":-6}}").andExpect(status().isBadRequest());
		save(owner, id, "{\"destinationCondition\":{\"parking\":\"ROOF\"}}").andExpect(status().isBadRequest());
	}

	@Test
	void servicesUsePartnerCatalogCodes() throws Exception {
		long id = draftId(owner);
		save(owner, id, """
			{"services":{"moveType":"HOME","serviceOptions":["FULL_PACKING","CLEANING","CLEANING"]},"memo":" 피아노 있음 "}
			""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.services.moveType").value("HOME"))
			.andExpect(jsonPath("$.data.services.serviceOptions.length()").value(2))
			.andExpect(jsonPath("$.data.memo").value("피아노 있음"));
		save(owner, id, "{\"services\":{\"moveType\":\"FULL_PACKING\"}}").andExpect(status().isBadRequest());
		save(owner, id, "{\"services\":{\"moveType\":\"HOME\",\"serviceOptions\":[\"OFFICE\"]}}")
			.andExpect(status().isBadRequest());
		save(owner, id, "{\"services\":{\"moveType\":\"OFFICE\",\"serviceOptions\":[]}}")
			.andExpect(jsonPath("$.data.services.serviceOptions.length()").value(0));
	}

	@Test
	void draftPreviewsIncludedInventoryItemsOnly() throws Exception {
		long id = draftId(owner);
		long chairId = importInventoryExcludingChair();
		mockMvc.perform(bearer(get(base() + "/" + id + "/inventory"), viewer)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.live").value(true))
			.andExpect(jsonPath("$.data.items.length()").value(1))
			.andExpect(jsonPath("$.data.items[0].name").value("3인 소파"))
			.andExpect(jsonPath("$.data.summary.excludedCount").value(1))
			.andExpect(jsonPath("$.data.summary.totalVolumeM3").value(1.296));
		assertThat(chairId).isPositive();
		save(owner, id, "{\"attachments\":{\"includeInventory\":false,\"attachLayout\":true}}")
			.andExpect(jsonPath("$.data.includeInventory").value(false));
		mockMvc.perform(bearer(get(base() + "/" + id + "/inventory"), owner))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data").doesNotExist());
	}

	/** 보유 가구를 가져오고 방 밖 의자를 이사 대상에서 뺀다. 의자 품목 ID를 돌려준다. */
	long importInventoryExcludingChair() throws Exception {
		String moving = "/api/projects/" + projectId + "/moving-items";
		JsonNode items = data(mockMvc.perform(bearer(post(moving + "/imports"), owner).with(csrf()))
			.andExpect(status().isOk())).get("inventory").get("items");
		long chairId = 0;
		for (JsonNode item : items) {
			if ("chair-out".equals(item.get("sourceFurnitureId").asString())) chairId = item.get("id").asLong();
		}
		mockMvc.perform(bearer(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
				moving + "/" + chairId + "/inclusion"), owner).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"included\":false}")).andExpect(status().isOk());
		return chairId;
	}

	@Test
	void inventorySnapshotDoesNotFollowLaterEdits() throws Exception {
		importInventoryExcludingChair();
		String snapshot = snapshotService.captureInventory(projectId, owner.getId(), java.time.LocalDateTime.now());
		jdbcTemplate.update("UPDATE moving_item SET width_mm = 10, name = '바뀐 소파' WHERE source_furniture_id = 'sofa-a'");
		jdbcTemplate.update("UPDATE moving_item SET deleted_at = CURRENT_TIMESTAMP");
		var frozen = snapshotService.readInventory(snapshot);
		assertThat(frozen.live()).isFalse();
		assertThat(frozen.items()).hasSize(1);
		assertThat(frozen.items().get(0).name()).isEqualTo("3인 소파");
		assertThat(frozen.items().get(0).widthMm()).isEqualByComparingTo("1800");
		assertThat(frozen.summary().totalVolumeM3()).isEqualByComparingTo("1.296");
	}

	@Test
	void layoutIsPreviewedLiveAndPinnedAsNamedVersion() throws Exception {
		long id = draftId(owner);
		mockMvc.perform(bearer(get(base() + "/" + id + "/layout"), viewer)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pinned").value(false))
			.andExpect(jsonPath("$.data.pages[0].furniture[0].name").value("3인 소파"));
		Long versionId = snapshotService.pinLayout(projectId, owner.getId(), id);
		assertThat(jdbcTemplate.queryForObject("SELECT name FROM layout_version WHERE id = ?", String.class, versionId))
			.isEqualTo("견적 요청 #" + id + " 첨부");
		jdbcTemplate.update("UPDATE workspace_document SET pages = REPLACE(pages, '3인 소파', '새 소파') WHERE project_id = ?",
			projectId);
		var pinned = snapshotService.readLayout(projectId, owner.getId(), versionId);
		assertThat(pinned.pinned()).isTrue();
		assertThat(pinned.pages().toString()).contains("3인 소파").doesNotContain("새 소파");
	}

	@Test
	void draftCanBeResumedAndShowsWhatIsMissing() throws Exception {
		mockMvc.perform(bearer(get(base() + "/draft"), owner)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data").doesNotExist());
		long id = draftId(owner);
		save(owner, id, "{\"origin\":{\"postalCode\":\"06236\",\"address\":\"서울 강남구 테헤란로 152\",\"regionCode\":\"SEOUL\"}}");
		mockMvc.perform(bearer(get(base() + "/draft"), editor)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.origin.address").value("서울 강남구 테헤란로 152"))
			.andExpect(jsonPath("$.data.missing[0]").value("DESTINATION_ADDRESS"));
		fillComplete(id).andExpect(jsonPath("$.data.missing.length()").value(0));
	}

	@Test
	void publishFreezesInventoryAndLayoutAndLocksDraft() throws Exception {
		importInventoryExcludingChair();
		long id = draftId(owner);
		publish(owner, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("QUOTE_INCOMPLETE"));
		fillComplete(id);
		publish(editor, id).andExpect(status().isForbidden());
		JsonNode published = data(publish(owner, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("OPEN"))
			.andExpect(jsonPath("$.data.closesAt").exists())
			.andExpect(jsonPath("$.data.layoutVersionId").exists()));
		publish(owner, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.publishedAt").value(published.get("publishedAt").asString()));
		assertThat(count("SELECT COUNT(*) FROM layout_version WHERE project_id = ? AND name IS NOT NULL", projectId)).isEqualTo(1);

		// 원본을 바꿔도 게시된 첨부는 그대로다.
		jdbcTemplate.update("UPDATE moving_item SET name = '바뀐 소파', width_mm = 10 WHERE project_id = ?", projectId);
		jdbcTemplate.update("UPDATE workspace_document SET pages = REPLACE(pages, '3인 소파', '새 소파') WHERE project_id = ?", projectId);
		mockMvc.perform(bearer(get(base() + "/" + id + "/inventory"), viewer))
			.andExpect(jsonPath("$.data.live").value(false))
			.andExpect(jsonPath("$.data.items[0].name").value("3인 소파"))
			.andExpect(jsonPath("$.data.summary.totalVolumeM3").value(1.296));
		mockMvc.perform(bearer(get(base() + "/" + id + "/layout"), viewer))
			.andExpect(jsonPath("$.data.pinned").value(true))
			.andExpect(jsonPath("$.data.pages[0].furniture[0].name").value("3인 소파"));
		save(owner, id, "{\"memo\":\"고치기\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("QUOTE_409"));
	}

	@Test
	void concurrentPublishCreatesOneVersion() throws Exception {
		importInventoryExcludingChair();
		long id = draftId(owner);
		fillComplete(id);
		java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(4);
		java.util.concurrent.CyclicBarrier barrier = new java.util.concurrent.CyclicBarrier(4);
		try {
			java.util.List<java.util.concurrent.Callable<Integer>> calls = new java.util.ArrayList<>();
			for (int index = 0; index < 4; index++) {
				calls.add(() -> { barrier.await(); return publish(owner, id).andReturn().getResponse().getStatus(); });
			}
			for (var future : executor.invokeAll(calls)) assertThat(future.get()).isEqualTo(200);
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(count("SELECT COUNT(*) FROM layout_version WHERE project_id = ? AND name IS NOT NULL", projectId)).isEqualTo(1);
	}

	@Test
	void failedPublishRollsBackSnapshotAndStatus() throws Exception {
		importInventoryExcludingChair();
		long id = draftId(owner);
		fillComplete(id);
		// 이름 붙인 버전 한도(100)를 채워 배치 고정이 실패하게 한다.
		jdbcTemplate.update("INSERT INTO layout_version (project_id, version_no, name, through_seq, saved_by, page_count, pages, created_at) "
			+ "SELECT ?, x, '채움', 0, ?, 1, '[]', CURRENT_TIMESTAMP FROM SYSTEM_RANGE(1, 100)", projectId, owner.getId());
		publish(owner, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("VERSION_409"));
		assertThat(jdbcTemplate.queryForObject("SELECT status FROM quote_request WHERE id = ?", String.class, id))
			.isEqualTo("DRAFT");
		assertThat(jdbcTemplate.queryForObject("SELECT inventory_snapshot FROM quote_request WHERE id = ?", String.class, id))
			.isNull();
	}

	@Test
	void publishRequiresIncludedInventoryWhenAttached() throws Exception {
		long id = draftId(owner);
		fillComplete(id);
		publish(owner, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("QUOTE_INCOMPLETE"));
		save(owner, id, "{\"attachments\":{\"includeInventory\":false,\"attachLayout\":false}}");
		publish(owner, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.layoutVersionId").doesNotExist());
	}

	@Test
	void deadlineRejectsTooSoonAndClosesExpiredRequests() throws Exception {
		importInventoryExcludingChair();
		long id = draftId(owner);
		fillComplete(id);
		save(owner, id, "{\"schedule\":{\"moveDate\":\"" + LocalDate.now(java.time.ZoneId.of("Asia/Seoul"))
			+ "\",\"preferredTime\":\"FLEXIBLE\"}}").andExpect(status().isOk());
		publish(owner, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("QUOTE_SCHEDULE_400"));
		fillComplete(id);
		publish(owner, id).andExpect(jsonPath("$.data.status").value("OPEN"));

		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2000-01-01 00:00:00' WHERE id = ?", id);
		mockMvc.perform(bearer(get(base() + "/" + id), viewer)).andExpect(jsonPath("$.data.status").value("CLOSED"));
		publish(owner, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("QUOTE_STATE_409"));
		save(owner, id, "{\"memo\":\"x\"}").andExpect(status().isConflict());
	}

	@Test
	void targetsUseOriginRegionAndCurrentPartnerStatus() throws Exception {
		partner("포함-가정", "APPROVED", "ACTIVE", "OPEN", "SEOUL", "HOME");
		partner("정지", "APPROVED", "SUSPENDED", "OPEN", "SEOUL", "HOME");
		partner("휴업", "APPROVED", "ACTIVE", "PAUSED", "SEOUL", "HOME");
		partner("부산", "APPROVED", "ACTIVE", "OPEN", "BUSAN", "HOME");
		partner("심사중", "PENDING", "ACTIVE", "OPEN", "SEOUL", "HOME");
		partner("포함-유형미설정", "APPROVED", "ACTIVE", "OPEN", "SEOUL", null);
		partner("사무실만", "APPROVED", "ACTIVE", "OPEN", "SEOUL", "OFFICE");
		partner("도착지만", "APPROVED", "ACTIVE", "OPEN", "GYEONGGI", "HOME");
		long id = draftId(owner);
		fillComplete(id);
		mockMvc.perform(bearer(get(base() + "/" + id + "/targets"), viewer)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.basis").value("ORIGIN_REGION"))
			.andExpect(jsonPath("$.data.regionCode").value("SEOUL"))
			.andExpect(jsonPath("$.data.count").value(2))
			.andExpect(jsonPath("$.data.companies[0].name").value("포함-가정"))
			.andExpect(jsonPath("$.data.companies[1].name").value("포함-유형미설정"));
		jdbcTemplate.update("UPDATE moving_company SET service_status = 'SUSPENDED' WHERE name = '포함-가정'");
		mockMvc.perform(bearer(get(base() + "/" + id + "/targets"), owner)).andExpect(jsonPath("$.data.count").value(1));
	}

	void partner(String name, String approval, String service, String business, String region, String moveType) {
		AppUser manager = completedUser("업체" + name);
		jdbcTemplate.update("""
			INSERT INTO moving_company (manager_id, name, approval_status, service_status, business_status, created_at, updated_at)
			VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
			""", manager.getId(), name, approval, service, business);
		Long companyId = jdbcTemplate.queryForObject("SELECT id FROM moving_company WHERE manager_id = ?", Long.class,
			manager.getId());
		jdbcTemplate.update("INSERT INTO moving_company_region (company_id, region_code) VALUES (?, ?)", companyId, region);
		if (moveType != null) {
			jdbcTemplate.update("INSERT INTO moving_company_service (company_id, service_code) VALUES (?, ?)", companyId, moveType);
		}
	}

	@Test
	void listShowsOwnProjectRequestsWithoutDetailAddress() throws Exception {
		long id = draftId(owner);
		fillComplete(id);
		mockMvc.perform(bearer(get(base()), viewer)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].id").value(id))
			.andExpect(jsonPath("$.data[0].fromRegion").value("SEOUL"))
			.andExpect(jsonPath("$.data[0].addressDetail").doesNotExist());
		mockMvc.perform(bearer(get(base()), outsider)).andExpect(status().isForbidden());
		Long otherProject = createProject(outsider);
		mockMvc.perform(bearer(get("/api/projects/" + otherProject + "/quote-requests"), outsider))
			.andExpect(jsonPath("$.data.length()").value(0));
	}

	@Test
	void cancelAndReRequestKeepHistory() throws Exception {
		importInventoryExcludingChair();
		long id = draftId(owner);
		fillComplete(id);
		publish(owner, id).andExpect(status().isOk());
		String reKey = UUID.randomUUID().toString();
		reRequest(owner, id, reKey).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("QUOTE_STATE_409"));
		cancel(editor, id).andExpect(status().isForbidden());
		cancel(owner, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.cancelReason").value("조건 변경"));
		cancel(owner, id).andExpect(status().isOk());

		long next = data(reRequest(owner, id, reKey).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("DRAFT"))
			.andExpect(jsonPath("$.data.previousRequestId").value(id))
			.andExpect(jsonPath("$.data.origin.addressDetail").value("1201호"))
			.andExpect(jsonPath("$.data.services.serviceOptions[0]").value("FULL_PACKING"))
			.andExpect(jsonPath("$.data.missing.length()").value(0))).get("id").asLong();
		reRequest(owner, id, reKey).andExpect(jsonPath("$.data.id").value(next));
		reRequest(owner, id, UUID.randomUUID().toString()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("QUOTE_ACTIVE_409"));
		// 이전 요청과 고정본은 그대로다.
		mockMvc.perform(bearer(get(base() + "/" + id + "/inventory"), owner))
			.andExpect(jsonPath("$.data.items[0].name").value("3인 소파"));
		mockMvc.perform(bearer(get(base()), owner)).andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].previousRequestId").value(id));
		publish(owner, next).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("OPEN"));
	}

	@Test
	void otherProjectRequestsCannotBeReadOrChanged() throws Exception {
		Long otherProject = createProject(outsider);
		long foreign = data(mockMvc.perform(bearer(post("/api/projects/" + otherProject + "/quote-requests"), outsider)
			.with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"createKey\":\"" + UUID.randomUUID() + "\"}"))).get("id").asLong();
		mockMvc.perform(bearer(get(base() + "/" + foreign), owner)).andExpect(status().isNotFound());
		save(owner, foreign, "{\"memo\":\"침범\"}").andExpect(status().isNotFound());
		publish(owner, foreign).andExpect(status().isNotFound());
		cancel(owner, foreign).andExpect(status().isNotFound());
		mockMvc.perform(bearer(get(base() + "/" + foreign + "/inventory"), owner)).andExpect(status().isNotFound());
		mockMvc.perform(bearer(get("/api/projects/" + otherProject + "/quote-requests/" + foreign), owner))
			.andExpect(status().isForbidden());
		assertThat(jdbcTemplate.queryForObject("SELECT memo FROM quote_request WHERE id = ?", String.class, foreign)).isNull();
	}

	ResultActions cancel(AppUser user, long id) throws Exception {
		return mockMvc.perform(bearer(post(base() + "/" + id + "/cancel"), user).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"조건 변경\"}"));
	}

	ResultActions reRequest(AppUser user, long id, String key) throws Exception {
		return mockMvc.perform(bearer(post(base() + "/" + id + "/re-request"), user).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"createKey\":\"" + key + "\"}"));
	}

	ResultActions publish(AppUser user, long id) throws Exception {
		return mockMvc.perform(bearer(post(base() + "/" + id + "/publish"), user).with(csrf()));
	}

	/** 게시에 필요한 항목을 모두 채운다. 이사일은 열흘 뒤 */
	ResultActions fillComplete(long id) throws Exception {
		LocalDate moveDate = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).plusDays(10);
		return save(owner, id, """
			{"origin":{"postalCode":"06236","address":"서울 강남구 테헤란로 152","addressDetail":"1201호","regionCode":"SEOUL"},
			 "destination":{"postalCode":"13529","address":"경기 성남시 분당구 판교역로 166","regionCode":"GYEONGGI"},
			 "originCondition":{"floor":12,"elevator":true,"parking":"AVAILABLE"},
			 "destinationCondition":{"floor":3,"elevator":false,"parking":"LIMITED"},
			 "schedule":{"moveDate":"%s","preferredTime":"MORNING"},
			 "services":{"moveType":"HOME","serviceOptions":["FULL_PACKING"]}}
			""".formatted(moveDate)).andExpect(status().isOk());
	}

	long draftId(AppUser user) throws Exception {
		return data(create(user, UUID.randomUUID().toString())).get("id").asLong();
	}

	ResultActions save(AppUser user, long id, String body) throws Exception {
		return mockMvc.perform(bearer(put(base() + "/" + id), user).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	Long createProject(AppUser user) {
		Long id = projectService.createProject(user.getId(), "이사할 집", LocalDate.of(2027, 3, 1),
			UUID.randomUUID().toString()).id();
		documentService.open(id, user.getId());
		jdbcTemplate.update("UPDATE workspace_document SET pages = ? WHERE project_id = ?", PAGES, id);
		return id;
	}

	ResultActions create(AppUser user, String key) throws Exception {
		return mockMvc.perform(bearer(post(base()), user).with(csrf()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"createKey\":\"" + key + "\"}"));
	}

	String base() {
		return "/api/projects/" + projectId + "/quote-requests";
	}

	JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	int count(String sql, Object... args) {
		return jdbcTemplate.queryForObject(sql, Integer.class, args);
	}

	MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, AppUser user) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenService.issue(user.getId()).accessToken());
	}

	AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM quote_request_service");
		jdbcTemplate.update("UPDATE quote_request SET previous_request_id = NULL");
		jdbcTemplate.update("DELETE FROM quote_request");
		jdbcTemplate.update("DELETE FROM moving_company_service");
		jdbcTemplate.update("DELETE FROM moving_company_region");
		jdbcTemplate.update("DELETE FROM partner_review_event");
		jdbcTemplate.update("DELETE FROM admin_audit_log");
		jdbcTemplate.update("DELETE FROM partner_document");
		jdbcTemplate.update("DELETE FROM moving_company");
		jdbcTemplate.update("DELETE FROM moving_item");
		jdbcTemplate.update("DELETE FROM share_link");
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM auth_refresh_token");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
