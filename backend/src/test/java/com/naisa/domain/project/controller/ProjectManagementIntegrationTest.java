package com.naisa.domain.project.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.MoveProjectRepository;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;
import com.naisa.domain.user.repository.RefreshTokenRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectManagementIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ProjectService projectService;

	@Autowired
	private MoveProjectRepository moveProjectRepository;

	@Autowired
	private ProjectMemberRepository projectMemberRepository;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private OAuthIdentityRepository oAuthIdentityRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private TokenService tokenService;

	private AppUser owner;
	private AppUser editor;
	private AppUser outsider;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		editor = completedUser("편집자");
		outsider = completedUser("비참여자");
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void createsProjectWithOnlyNameAndUpdatesOptionalDetails() throws Exception {
		String createKey = UUID.randomUUID().toString();
		MvcResult created = mockMvc.perform(post("/api/projects")
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"  새 집  \",\"createKey\":\"" + createKey + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("새 집"))
			.andExpect(jsonPath("$.data.moveDate").doesNotExist())
			.andExpect(jsonPath("$.data.address").doesNotExist())
			.andReturn();
		long id = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

		mockMvc.perform(put("/api/projects/{id}", id)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"새 집\",\"moveDate\":\"2027-02-20\",\"address\":\"  서울시  \"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.address").value("서울시"))
			.andExpect(jsonPath("$.data.moveDate").value("2027-02-20"));
	}

	@Test
	void createsProjectForAuthenticatedOwnerAndReturnsWorkspaceIdentifier() throws Exception {
		String createKey = UUID.randomUUID().toString();
		MvcResult result = mockMvc.perform(post("/api/projects")
				.with(oauth2Login().oauth2User(principal(owner)))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"name":"새 집 이사","moveDate":"2027-02-20","createKey":"%s","ownerId":%d}
					""".formatted(createKey, outsider.getId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").isNumber())
			.andExpect(jsonPath("$.data.workspaceId").isNumber())
			.andExpect(jsonPath("$.data.owner.id").value(owner.getId()))
			.andExpect(jsonPath("$.data.role").value("OWNER"))
			.andReturn();

		JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
		assertThat(data.path("workspaceId").asLong()).isEqualTo(data.path("id").asLong());

		assertThat(moveProjectRepository.count()).isEqualTo(1);
		assertThat(moveProjectRepository.findByOwnerIdAndCreateKey(owner.getId(), createKey))
			.hasValueSatisfying(project -> assertThat(project.getOwnerId()).isEqualTo(owner.getId()));
	}

	@Test
	void returnsSameProjectWhenCreateRequestIsRetried() {
		String createKey = UUID.randomUUID().toString();
		var first = projectService.createProject(owner.getId(), "중복 방지", LocalDate.of(2027, 3, 1), createKey);
		var second = projectService.createProject(owner.getId(), "다른 요청명", LocalDate.of(2027, 4, 1), createKey);

		assertThat(second.id()).isEqualTo(first.id());
		assertThat(second.name()).isEqualTo("중복 방지");
		assertThat(moveProjectRepository.count()).isEqualTo(1);
	}

	@Test
	void preventsDuplicateProjectsDuringConcurrentCreate() throws Exception {
		String createKey = UUID.randomUUID().toString();
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
			Future<Long> first = executor.submit(() -> createConcurrently(createKey, ready, start));
			Future<Long> second = executor.submit(() -> createConcurrently(createKey, ready, start));
			ready.await();
			start.countDown();

			assertThat(first.get()).isEqualTo(second.get());
			assertThat(moveProjectRepository.count()).isEqualTo(1);
		}
	}

	@Test
	void listsOwnedAndParticipatingProjectsOnceWithRoles() throws Exception {
		var owned = projectService.createProject(owner.getId(), "소유 프로젝트",
			LocalDate.of(2027, 1, 1), UUID.randomUUID().toString());
		var participated = projectService.createProject(editor.getId(), "참여 프로젝트",
			LocalDate.of(2027, 2, 1), UUID.randomUUID().toString());
		projectMemberRepository.insert(participated.id(), owner.getId(), ProjectRole.EDITOR);

		mockMvc.perform(get("/api/projects?page=0&size=10")
				.with(oauth2Login().oauth2User(principal(owner))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(2))
			.andExpect(jsonPath("$.data.content[*].role")
				.value(containsInAnyOrder("OWNER", "EDITOR")));
	}

	@Test
	void jwtPrincipalCanOnlyListAndOpenAccessibleWorkspaces() throws Exception {
		var project = projectService.createProject(owner.getId(), "권한 프로젝트",
			LocalDate.of(2027, 1, 1), UUID.randomUUID().toString());
		projectMemberRepository.insert(project.id(), editor.getId(), ProjectRole.VIEWER);
		String ownerAccess = tokenService.issue(owner.getId()).accessToken();
		String editorAccess = tokenService.issue(editor.getId()).accessToken();
		String outsiderAccess = tokenService.issue(outsider.getId()).accessToken();

		mockMvc.perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderAccess))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(0));
		mockMvc.perform(get("/api/projects/{id}", project.id())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderAccess))
			.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PROJECT_403"));
		mockMvc.perform(get("/api/projects/{id}", project.id())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAccess))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("OWNER"));
		mockMvc.perform(get("/api/projects/{id}", project.id())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + editorAccess))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("VIEWER"));
	}

	@Test
	void allowsParticipantDetailAndRejectsOutsider() throws Exception {
		var project = projectService.createProject(owner.getId(), "공유 프로젝트",
			LocalDate.of(2027, 5, 1), UUID.randomUUID().toString());
		projectMemberRepository.insert(project.id(), editor.getId(), ProjectRole.VIEWER);

		mockMvc.perform(get("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(editor))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("VIEWER"));

		mockMvc.perform(get("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(outsider))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PROJECT_403"));
	}

	@Test
	void onlyOwnerCanUpdateAndDeleteProject() throws Exception {
		var project = projectService.createProject(owner.getId(), "수정 전",
			LocalDate.of(2027, 6, 1), UUID.randomUUID().toString());
		projectMemberRepository.insert(project.id(), editor.getId(), ProjectRole.EDITOR);

		mockMvc.perform(put("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(editor))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"권한 없음\",\"moveDate\":\"2027-06-02\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PROJECT_403"));

		mockMvc.perform(put("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"수정 후\",\"moveDate\":\"2027-06-03\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("수정 후"));

		mockMvc.perform(delete("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(editor))).with(csrf()))
			.andExpect(status().isForbidden());

		mockMvc.perform(delete("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf()))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/projects/{id}", project.id())
				.with(oauth2Login().oauth2User(principal(owner))))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PROJECT_404"));
	}

	@Test
	void validatesAuthenticationSignupCsrfAndRequestBody() throws Exception {
		String body = """
			{"name":"프로젝트","moveDate":"2027-01-01","createKey":"%s"}
			""".formatted(UUID.randomUUID());
		mockMvc.perform(post("/api/projects").with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isUnauthorized());

		AppUser incomplete = appUserRepository.save(new AppUser("미완료", "incomplete@example.com"));
		mockMvc.perform(post("/api/projects").with(oauth2Login().oauth2User(principal(incomplete))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("USER_403"));

		mockMvc.perform(post("/api/projects").with(oauth2Login().oauth2User(principal(owner)))
				.contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMMON_403"));

		mockMvc.perform(post("/api/projects").with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\" \",\"moveDate\":null,\"createKey\":\"invalid\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
	}

	@Test
	void rejectsDatesOutsideMysqlRangeBeforeSaving() throws Exception {
		String createKey = UUID.randomUUID().toString();
		for (String invalidDate : List.of("0999-12-31", "+10000-01-01")) {
			mockMvc.perform(post("/api/projects")
					.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"날짜 검사","moveDate":"%s","createKey":"%s"}
						""".formatted(invalidDate, createKey)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("COMMON_400"));
		}
		assertThat(moveProjectRepository.count()).isZero();

		mockMvc.perform(post("/api/projects")
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"name":"날짜 경계","moveDate":"9999-12-31","createKey":"%s"}
					""".formatted(createKey)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.moveDate").value("9999-12-31"));
		Long projectId = moveProjectRepository.findByOwnerIdAndCreateKey(owner.getId(), createKey)
			.orElseThrow().getId();
		mockMvc.perform(put("/api/projects/{id}", projectId)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"날짜 검사\",\"moveDate\":\"+10000-01-01\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
		assertThat(projectService.getProject(projectId, owner.getId()).moveDate())
			.isEqualTo(LocalDate.of(9999, 12, 31));
	}

	@Test
	void acceptsUuidV7AsIdempotencyKey() throws Exception {
		String createKey = "017f22e2-79b0-7cc3-98c4-dc0c0c07398f";
		String body = """
			{"name":"UUIDv7 프로젝트","moveDate":"2027-02-20","createKey":"%s"}
			""".formatted(createKey);
		for (int attempt = 0; attempt < 2; attempt++) {
			mockMvc.perform(post("/api/projects")
					.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
					.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("UUIDv7 프로젝트"));
		}
		assertThat(moveProjectRepository.count()).isEqualTo(1);
	}

	@Test
	void validatesProjectNameAfterTrimmingOnCreateAndUpdate() throws Exception {
		String normalizedName = "가".repeat(100);
		String paddedName = " " + normalizedName + " ";
		String createKey = UUID.randomUUID().toString();
		mockMvc.perform(post("/api/projects")
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"name":"%s","moveDate":"2027-02-20","createKey":"%s"}
					""".formatted(paddedName, createKey)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value(normalizedName));

		Long projectId = moveProjectRepository.findByOwnerIdAndCreateKey(owner.getId(), createKey)
			.orElseThrow().getId();
		mockMvc.perform(put("/api/projects/{id}", projectId)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"name":"%s","moveDate":"2027-03-01"}
					""".formatted(paddedName)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value(normalizedName));
	}

	private Long createConcurrently(String createKey, CountDownLatch ready, CountDownLatch start) throws Exception {
		ready.countDown();
		start.await();
		return projectService.createProject(owner.getId(), "동시 생성",
			LocalDate.of(2027, 7, 1), createKey).id();
	}

	private AppUser completedUser(String name) {
		AppUser user = appUserRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		appUserRepository.completeSignup(user);
		return user;
	}

	private NaisaOAuth2User principal(AppUser user) {
		return new NaisaOAuth2User(user.getId(), user.getDisplayName(), Map.of("id", "test-" + user.getId()),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}

	private void cleanDatabase() {
		refreshTokenRepository.deleteAll();
		projectMemberRepository.deleteAll();
		moveProjectRepository.deleteAll();
		oAuthIdentityRepository.deleteAll();
		appUserRepository.deleteAll();
	}
}
