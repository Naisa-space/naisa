package com.naisa.domain.workspace.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.workspace.domain.EditOperation;
import com.naisa.domain.workspace.domain.LayoutVersion;
import com.naisa.domain.workspace.service.VersionService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VersionIntegrationTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private WorkspaceDocumentService documentService;
	@Autowired
	private VersionService versionService;
	@Autowired
	private ProjectMemberRepository projectMemberRepository;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private AppUser owner;
	private AppUser viewer;
	private AppUser outsider;
	private Long projectId;
	private String pageId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		viewer = completedUser("보는 사람");
		outsider = completedUser("모르는 사람");
		projectId = projectService.createProject(owner.getId(), "성수동 집", LocalDate.of(2027, 3, 1), null,
			UUID.randomUUID().toString()).id();
		projectMemberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
		pageId = documentService.open(projectId, owner.getId()).pages().get(0).get("id").asString();
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void savesNamedVersionFromServerState() throws Exception {
		renamePage("거실 큰 안");

		JsonNode saved = data(save(owner, "{\"name\":\"  소파 큰 안  \"}").andExpect(status().isOk()));
		assertThat(saved.get("name").asString()).isEqualTo("소파 큰 안");
		assertThat(saved.get("versionNo").asInt()).isEqualTo(1);
		assertThat(saved.get("throughSeq").asLong()).isEqualTo(1);
		assertThat(saved.get("pageCount").asInt()).isEqualTo(1);
		assertThat(saved.get("savedBy").get("displayName").asString()).isEqualTo("소유자");

		// 버전은 그 시점에 고정되어, 뒤의 편집이 바뀌지 않는다.
		renamePage("침실 안");
		mockMvc.perform(get("/api/projects/{id}/versions/{versionId}", projectId, saved.get("id").asLong())
				.with(login(viewer)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.version.name").value("소파 큰 안"))
			.andExpect(jsonPath("$.data.pages[0].name").value("거실 큰 안"));
		mockMvc.perform(get("/api/projects/{id}/versions", projectId).with(login(viewer)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].pages").doesNotExist());
	}

	@Test
	void reusesLatestAutoVersionWhenNothingChanged() throws Exception {
		renamePage("첫 안");
		long first = data(save(owner, null)).get("id").asLong();
		JsonNode again = data(save(owner, "{\"name\":\"   \"}"));
		assertThat(again.get("id").asLong()).isEqualTo(first);
		assertThat(again.get("name").isNull()).isTrue();

		renamePage("둘째 안");
		long second = data(save(owner, "{}")).get("id").asLong();
		assertThat(second).isNotEqualTo(first);
		assertThat(versionCount()).isEqualTo(2);
	}

	@Test
	void recordsStateBeforeEditingAfterInterval() throws Exception {
		renamePage("첫 안");
		// 빈 배치에서 시작한 첫 편집 전에는 남기지 않는다.
		assertThat(versionCount()).isZero();

		renamePage("둘째 안");
		assertThat(versionCount()).isEqualTo(1);
		assertThat(latestPageName()).isEqualTo("첫 안");

		// 30분이 지나지 않았으면 다시 남기지 않는다.
		renamePage("셋째 안");
		assertThat(versionCount()).isEqualTo(1);

		jdbcTemplate.update("UPDATE layout_version SET created_at = DATEADD('MINUTE', -31, created_at)");
		renamePage("넷째 안");
		assertThat(versionCount()).isEqualTo(2);
		assertThat(latestPageName()).isEqualTo("셋째 안");
		mockMvc.perform(get("/api/projects/{id}/versions", projectId).with(login(owner)))
			.andExpect(jsonPath("$.data[0].name").doesNotExist())
			.andExpect(jsonPath("$.data[0].throughSeq").value(3))
			.andExpect(jsonPath("$.data[1].throughSeq").value(1));
	}

	@Test
	void keepsRecentAutoVersionsAndAllNamedVersions() throws Exception {
		renamePage("이름 붙인 안");
		save(owner, "{\"name\":\"남길 안\"}").andExpect(status().isOk());
		for (int index = 0; index < 32; index++) {
			renamePage("자동 " + index);
			save(owner, null).andExpect(status().isOk());
		}

		List<JsonNode> versions = list();
		assertThat(versions.stream().filter(version -> version.get("name").isNull())).hasSize(30);
		assertThat(versions.getLast().get("name").asString()).isEqualTo("남길 안");
		assertThat(versions.getFirst().get("versionNo").asInt()).isEqualTo(33);
		// 오래된 자동 버전은 지워져서 다시 열 수 없다.
		Long removed = jdbcTemplate.queryForObject(
			"SELECT MIN(id) FROM layout_version WHERE name IS NULL", Long.class) - 1;
		mockMvc.perform(get("/api/projects/{id}/versions/{versionId}", projectId, removed).with(login(owner)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("VERSION_404"));
	}

	@Test
	void onlyEditorsSaveAndOnlyMembersRead() throws Exception {
		renamePage("첫 안");
		long id = data(save(owner, "{\"name\":\"첫 안\"}")).get("id").asLong();

		save(viewer, "{\"name\":\"보는 사람 안\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PROJECT_403"));
		// 참여하지 않은 사람은 프로젝트 API와 같이 403이다.
		save(outsider, null).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/projects/{id}/versions", projectId).with(login(outsider)))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/projects/{id}/versions/{versionId}", projectId, id).with(login(outsider)))
			.andExpect(status().isForbidden());

		// 다른 프로젝트의 버전 번호로는 열 수 없다.
		Long otherProject = projectService.createProject(outsider.getId(), "다른 집", null, null,
			UUID.randomUUID().toString()).id();
		mockMvc.perform(get("/api/projects/{id}/versions/{versionId}", otherProject, id).with(login(outsider)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("VERSION_404"));
		assertThat(versionCount()).isEqualTo(1);
	}

	@Test
	void validatesNameAndLimitsNamedVersions() throws Exception {
		save(owner, "{\"name\":\"" + "가".repeat(41) + "\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
		save(owner, "{\"name\":\"" + "가".repeat(40) + "\"}").andExpect(status().isOk());

		for (int index = 1; index < 100; index++) {
			versionService.save(projectId, owner.getId(), "안 " + index);
		}
		save(owner, "{\"name\":\"하나 더\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("VERSION_409"));
		// 자동 버전은 이름 붙인 버전 상한과 상관없다.
		renamePage("바뀐 안");
		save(owner, null).andExpect(status().isOk());
	}

	@Test
	void startsDocumentWhenSavingBeforeAnyoneOpened() throws Exception {
		Long fresh = projectService.createProject(owner.getId(), "새 집", null, null,
			UUID.randomUUID().toString()).id();
		JsonNode saved = data(save(owner, fresh, "{\"name\":\"빈 안\"}").andExpect(status().isOk()));
		assertThat(saved.get("throughSeq").asLong()).isZero();
		assertThat(saved.get("pageCount").asInt()).isEqualTo(1);
	}

	/** 동시에 저장해도 번호가 겹쳐 고유 키 오류로 실패하지 않는다. H2는 READ COMMITTED라 MySQL 스냅샷 문제는 재현하지 않는다. */
	@Test
	void numbersConcurrentSavesWithoutGaps() throws Exception {
		int threads = 8;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			List<Future<LayoutVersion>> results = new ArrayList<>();
			for (int index = 0; index < threads; index++) {
				String name = "동시 안 " + index;
				results.add(pool.submit(() -> {
					start.await();
					return versionService.save(projectId, owner.getId(), name);
				}));
			}
			start.countDown();
			List<Integer> numbers = new ArrayList<>();
			for (Future<LayoutVersion> result : results) {
				numbers.add(result.get(30, TimeUnit.SECONDS).versionNo());
			}
			assertThat(numbers).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7, 8);
		} finally {
			pool.shutdownNow();
		}
	}

	private void renamePage(String name) {
		ObjectNode value = objectMapper.createObjectNode().put("name", name);
		documentService.edit(projectId, owner.getId(), UUID.randomUUID().toString(),
			List.of(new EditOperation(EditOperation.Type.set, EditOperation.Target.page, pageId, null, null, value)));
	}

	private ResultActions save(AppUser user, String body) throws Exception {
		return save(user, projectId, body);
	}

	private ResultActions save(AppUser user, Long project, String body) throws Exception {
		var request = post("/api/projects/{id}/versions", project).with(login(user)).with(csrf());
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mockMvc.perform(request);
	}

	private JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	private List<JsonNode> list() throws Exception {
		JsonNode data = data(mockMvc.perform(get("/api/projects/{id}/versions", projectId).with(login(owner))));
		return data.valueStream().toList();
	}

	private int versionCount() {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM layout_version", Integer.class);
	}

	private String latestPageName() throws Exception {
		String pages = jdbcTemplate.queryForObject(
			"SELECT pages FROM layout_version ORDER BY version_no DESC LIMIT 1", String.class);
		return objectMapper.readTree(pages).get(0).get("name").asString();
	}

	private AppUser completedUser(String name) {
		AppUser user = appUserRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		appUserRepository.completeSignup(user);
		return user;
	}

	private RequestPostProcessor login(AppUser user) {
		return oauth2Login().oauth2User(new NaisaOAuth2User(user.getId(), user.getDisplayName(),
			Map.of("id", "test-" + user.getId()), List.of(new SimpleGrantedAuthority("ROLE_USER"))));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
