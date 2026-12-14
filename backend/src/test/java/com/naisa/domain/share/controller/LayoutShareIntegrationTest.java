package com.naisa.domain.share.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import com.naisa.domain.project.service.ProjectDeletionService;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.share.service.LayoutShareService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.workspace.domain.EditOperation;
import com.naisa.domain.workspace.service.VersionService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.global.security.NaisaOAuth2User;
import com.naisa.global.exception.BusinessException;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LayoutShareIntegrationTest {

	@Autowired MockMvc mockMvc;
	@Autowired ObjectMapper objectMapper;
	@Autowired ProjectService projectService;
	@Autowired ProjectDeletionService projectDeletionService;
	@Autowired ProjectMemberRepository memberRepository;
	@Autowired AppUserRepository userRepository;
	@Autowired WorkspaceDocumentService documentService;
	@Autowired VersionService versionService;
	@Autowired LayoutShareService shareService;
	@Autowired JdbcTemplate jdbcTemplate;

	private AppUser owner;
	private AppUser editor;
	private AppUser viewer;
	private Long projectId;
	private Long versionId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		editor = completedUser("편집자");
		viewer = completedUser("조회자");
		projectId = projectService.createProject(owner.getId(), "공유할 집", LocalDate.of(2027, 2, 3),
			"노출하면 안 되는 주소", UUID.randomUUID().toString()).id();
		memberRepository.insert(projectId, editor.getId(), ProjectRole.EDITOR);
		memberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
		prepareLayout();
		versionId = versionService.save(projectId, owner.getId(), "현장 배치본").id();
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void ownerIssuesHashedOneTimeTokenAndMembersCannotManage() throws Exception {
		JsonNode issued = data(issue(owner).andExpect(status().isOk()));
		String token = issued.get("token").asString();
		assertThat(token).hasSize(43);
		assertThat(issued.get("url").asString()).endsWith("/shared/layouts/" + token);
		String stored = jdbcTemplate.queryForObject("SELECT token_hash FROM share_link", String.class);
		assertThat(stored).hasSize(64).doesNotContain(token);

		mockMvc.perform(get("/api/projects/{id}/layout-shares/latest", projectId).with(login(owner)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("ACTIVE"))
			.andExpect(jsonPath("$.data.token").doesNotExist())
			.andExpect(jsonPath("$.data.url").doesNotExist());
		issue(editor).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PROJECT_403"));
		issue(viewer).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PROJECT_403"));
	}

	@Test
	void missingVersionIdIsRejectedAtRequestBoundary() throws Exception {
		mockMvc.perform(post("/api/projects/{id}/layout-shares", projectId).with(login(owner)).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
	}

	@Test
	void nonPositiveVersionIdIsRejectedAtRequestBoundary() throws Exception {
		for (long invalidId : List.of(0L, -1L)) {
			mockMvc.perform(post("/api/projects/{id}/layout-shares", projectId)
					.with(login(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
					.content("{\"versionId\":" + invalidId + "}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("COMMON_400"));
		}
	}

	@Test
	void concurrentIssueCreatesOnlyOneActiveShare() throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CyclicBarrier barrier = new CyclicBarrier(2);
		try {
			java.util.concurrent.Callable<String> request = () -> {
				barrier.await(10, TimeUnit.SECONDS);
				try {
					shareService.issue(projectId, versionId, owner.getId(), Duration.ofDays(7));
					return "ACTIVE";
				}
				catch (BusinessException exception) {
					return exception.getErrorCode().getCode();
				}
			};
			List<Future<String>> futures = List.of(executor.submit(request), executor.submit(request));
			List<String> results = List.of(
				futures.get(0).get(10, TimeUnit.SECONDS), futures.get(1).get(10, TimeUnit.SECONDS));
			assertThat(results).containsExactlyInAnyOrder("ACTIVE", "SHARE_409");
			assertThat(jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM share_link WHERE revoked_at IS NULL", Integer.class)).isEqualTo(1);
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void revokeRecoversAllLegacyActiveShares() throws Exception {
		JsonNode first = data(issue(owner));
		jdbcTemplate.update("UPDATE share_link SET expires_at = DATEADD('SECOND', -1, created_at) WHERE id = ?",
			first.get("id").asLong());
		JsonNode second = data(issue(owner));
		jdbcTemplate.update("UPDATE share_link SET expires_at = DATEADD('DAY', 1, created_at) WHERE id = ?",
			first.get("id").asLong());

		mockMvc.perform(delete("/api/projects/{id}/layout-shares/{shareId}", projectId,
			second.get("id").asLong()).with(login(owner)).with(csrf())).andExpect(status().isOk());

		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM share_link WHERE project_id = ? AND revoked_at IS NULL",
			Integer.class, projectId)).isZero();
	}

	@Test
	void concurrentDeleteAndIssueNeverLeavesPublicLink() throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CyclicBarrier barrier = new CyclicBarrier(2);
		try {
			Future<String> issued = executor.submit(() -> {
				barrier.await(10, TimeUnit.SECONDS);
				try {
					shareService.issue(projectId, versionId, owner.getId(), Duration.ofDays(7));
					return "ISSUED";
				}
				catch (BusinessException exception) {
					return exception.getErrorCode().getCode();
				}
			});
			Future<String> deleted = executor.submit(() -> {
				barrier.await(10, TimeUnit.SECONDS);
				projectDeletionService.deleteProject(projectId, owner.getId());
				return "DELETED";
			});
			assertThat(deleted.get(10, TimeUnit.SECONDS)).isEqualTo("DELETED");
			assertThat(issued.get(10, TimeUnit.SECONDS)).isIn("ISSUED", "PROJECT_404");
			assertThat(jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM share_link WHERE project_id = ? AND revoked_at IS NULL",
				Integer.class, projectId)).isZero();
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void anonymousReadsOnlyPublicSnapshotAndRoomGuide() throws Exception {
		String token = data(issue(owner)).get("token").asString();
		String body = mockMvc.perform(get("/api/public/layout-shares/{token}", token))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(header().string("Referrer-Policy", "no-referrer"))
			.andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
			.andExpect(header().doesNotExist("Set-Cookie"))
			.andExpect(jsonPath("$.data.coordinateSystem.unit").value("MM"))
			.andExpect(jsonPath("$.data.pages[0].rooms[0].name").value("거실"))
			.andExpect(jsonPath("$.data.pages[0].furniture[0].name").value("소파"))
			.andExpect(jsonPath("$.data.guides[0].rooms[0].furniture[0].offsetFromLeft").value(1500.0))
			.andExpect(jsonPath("$.data.guides[0].rooms[0].furniture[0].facing").value("왼쪽(-X)"))
			.andExpect(jsonPath("$.data.pages[0].floorPlan.imageId").doesNotExist())
			.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain(owner.getEmail(), owner.getDisplayName(), "노출하면 안 되는 주소",
			"savedBy", "createdBy", "tokenHash");
	}

	@Test
	void explicitNullFloorPlanIsReturnedWithoutServerError() throws Exception {
		String stored = jdbcTemplate.queryForObject(
			"SELECT pages FROM layout_version WHERE id = ?", String.class, versionId);
		JsonNode pages = objectMapper.readTree(stored);
		((ObjectNode)pages.get(0)).putNull("floorPlan");
		jdbcTemplate.update("UPDATE layout_version SET pages = ? WHERE id = ?", pages.toString(), versionId);

		String token = data(issue(owner)).get("token").asString();
		mockMvc.perform(get("/api/public/layout-shares/{token}", token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pages[0].floorPlan").doesNotExist());
	}

	@Test
	void publicGetIgnoresLoginJwtAndKeepsSecurityHeaders() throws Exception {
		String token = data(issue(owner)).get("token").asString();
		mockMvc.perform(get("/api/public/layout-shares/{token}", token)
				.header("Authorization", "Bearer invalid-token"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(header().string("Referrer-Policy", "no-referrer"))
			.andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
		mockMvc.perform(get("/api/public/layout-shares/not-a-token"))
			.andExpect(status().isNotFound())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(header().string("Referrer-Policy", "no-referrer"));
	}

	@Test
	void deletedProjectImmediatelyBlocksPublicSnapshot() throws Exception {
		String token = data(issue(owner)).get("token").asString();
		projectDeletionService.deleteProject(projectId, owner.getId());
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM share_link WHERE project_id = ? AND revoked_at IS NULL",
			Integer.class, projectId)).isZero();

		mockMvc.perform(get("/api/public/layout-shares/{token}", token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SHARE_404"))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void expiredAndRevokedLinksReturnNoLayoutData() throws Exception {
		JsonNode first = data(issue(owner));
		String token = first.get("token").asString();
		jdbcTemplate.update("UPDATE share_link SET expires_at = DATEADD('SECOND', -1, created_at)");
		mockMvc.perform(get("/api/public/layout-shares/{token}", token))
			.andExpect(status().isGone())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.error.code").value("SHARE_EXPIRED"))
			.andExpect(jsonPath("$.data").doesNotExist());

		JsonNode second = data(issue(owner));
		Long shareId = second.get("id").asLong();
		String secondToken = second.get("token").asString();
		mockMvc.perform(delete("/api/projects/{id}/layout-shares/{shareId}", projectId, shareId)
				.with(login(owner)).with(csrf()))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/public/layout-shares/{token}", secondToken))
			.andExpect(status().isGone())
			.andExpect(jsonPath("$.error.code").value("SHARE_REVOKED"))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void reissueAtomicallyBlocksOldTokenAndReturnsNewToken() throws Exception {
		JsonNode first = data(issue(owner));
		String oldToken = first.get("token").asString();
		JsonNode renewed = data(mockMvc.perform(post("/api/projects/{id}/layout-shares/{shareId}/reissue",
			projectId, first.get("id").asLong()).with(login(owner)).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"expiresInDays\":3}"))
			.andExpect(status().isOk()));
		String newToken = renewed.get("token").asString();
		assertThat(newToken).isNotEqualTo(oldToken);
		mockMvc.perform(get("/api/public/layout-shares/{token}", oldToken))
			.andExpect(status().isGone()).andExpect(jsonPath("$.error.code").value("SHARE_REVOKED"));
		mockMvc.perform(get("/api/public/layout-shares/{token}", newToken)).andExpect(status().isOk());
		mockMvc.perform(get("/api/public/layout-shares/not-a-token")).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SHARE_404"));
	}

	@Test
	void revokedShareCanBeReissuedOrReplacedWithAnotherVersion() throws Exception {
		JsonNode first = data(issue(owner));
		Long firstShareId = first.get("id").asLong();
		mockMvc.perform(delete("/api/projects/{id}/layout-shares/{shareId}", projectId, firstShareId)
				.with(login(owner)).with(csrf()))
			.andExpect(status().isOk());

		JsonNode sameVersion = data(mockMvc.perform(post(
			"/api/projects/{id}/layout-shares/{shareId}/reissue", projectId, firstShareId)
			.with(login(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isOk()));
		mockMvc.perform(delete("/api/projects/{id}/layout-shares/{shareId}", projectId,
				sameVersion.get("id").asLong()).with(login(owner)).with(csrf()))
			.andExpect(status().isOk());

		jdbcTemplate.update("UPDATE workspace_document SET seq = seq + 1 WHERE project_id = ?", projectId);
		Long otherVersionId = versionService.save(projectId, owner.getId(), "다른 저장 버전").id();
		JsonNode otherVersion = data(issue(owner, otherVersionId));
		assertThat(otherVersion.get("versionId").asLong()).isEqualTo(otherVersionId);
	}

	@Test
	void automaticCleanupKeepsSharedVersion() throws Exception {
		jdbcTemplate.update("UPDATE workspace_document SET seq = seq + 1 WHERE project_id = ?", projectId);
		Long sharedAutoVersionId = versionService.save(projectId, owner.getId(), null).id();
		JsonNode issued = data(issue(owner, sharedAutoVersionId));
		for (int index = 0; index < 31; index++) {
			jdbcTemplate.update("UPDATE workspace_document SET seq = seq + 1 WHERE project_id = ?", projectId);
			versionService.save(projectId, owner.getId(), null);
		}
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM layout_version WHERE id = ?",
			Integer.class, sharedAutoVersionId)).isEqualTo(1);
		mockMvc.perform(get("/api/public/layout-shares/{token}", issued.get("token").asString()))
			.andExpect(status().isOk());
	}

	@Test
	void automaticCleanupKeepsRevokedSharedVersion() throws Exception {
		jdbcTemplate.update("UPDATE workspace_document SET seq = seq + 1 WHERE project_id = ?", projectId);
		Long sharedAutoVersionId = versionService.save(projectId, owner.getId(), null).id();
		JsonNode issued = data(issue(owner, sharedAutoVersionId));
		mockMvc.perform(delete("/api/projects/{id}/layout-shares/{shareId}", projectId,
			issued.get("id").asLong()).with(login(owner)).with(csrf())).andExpect(status().isOk());
		for (int index = 0; index < 31; index++) {
			jdbcTemplate.update("UPDATE workspace_document SET seq = seq + 1 WHERE project_id = ?", projectId);
			versionService.save(projectId, owner.getId(), null);
		}
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM layout_version WHERE id = ?",
			Integer.class, sharedAutoVersionId)).isEqualTo(1);
	}

	private void prepareLayout() {
		JsonNode opened = documentService.open(projectId, owner.getId()).pages().get(0);
		String pageId = opened.get("id").asString();
		ObjectNode room = objectMapper.createObjectNode();
		room.put("id", "room-living").put("name", "거실").put("width", 4000).put("depth", 3000)
			.put("height", 2400).put("x", 100).put("z", 200).putArray("openings");
		ObjectNode furniture = objectMapper.createObjectNode();
		furniture.put("id", "furniture-sofa").put("number", 1).put("kind", "sofa").put("name", "소파")
			.put("status", "OWNED").put("width", 1800).put("depth", 800).put("height", 900)
			.put("x", 1600).put("z", 1200).put("rotation", 90);
		documentService.edit(projectId, owner.getId(), UUID.randomUUID().toString(), List.of(
			new EditOperation(EditOperation.Type.insert, EditOperation.Target.room, pageId, "room-living", null, room),
			new EditOperation(EditOperation.Type.insert, EditOperation.Target.furniture, pageId,
				"furniture-sofa", null, furniture)));
	}

	private ResultActions issue(AppUser user) throws Exception {
		return issue(user, versionId);
	}

	private ResultActions issue(AppUser user, Long targetVersionId) throws Exception {
		return mockMvc.perform(post("/api/projects/{id}/layout-shares", projectId).with(login(user)).with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"versionId\":" + targetVersionId + ",\"expiresInDays\":7}"));
	}

	private JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	private AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	private RequestPostProcessor login(AppUser user) {
		return oauth2Login().oauth2User(new NaisaOAuth2User(user.getId(), user.getDisplayName(),
			Map.of("id", "test-" + user.getId()), List.of(new SimpleGrantedAuthority("ROLE_USER"))));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM share_link");
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
