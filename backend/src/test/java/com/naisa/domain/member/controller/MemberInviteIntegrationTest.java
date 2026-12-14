package com.naisa.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.member.service.InviteService;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.project.service.ProjectDeletionService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberInviteIntegrationTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private ProjectDeletionService projectDeletionService;
	@Autowired
	private InviteService inviteService;
	@Autowired
	private ProjectMemberRepository projectMemberRepository;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private AppUser owner;
	private AppUser guest;
	private AppUser other;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		guest = completedUser("손님");
		other = completedUser("다른 사람");
		projectId = projectService.createProject(owner.getId(), "성수동 집", LocalDate.of(2027, 3, 1), null,
			UUID.randomUUID().toString()).id();
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void joinsWithLinkRoleWhenLinkHasNoPassword() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":false}");
		assertThat(code).matches("^[A-Za-z0-9_-]{22}$");

		mockMvc.perform(get("/api/invites/{code}", code).with(login(guest)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.projectId").value(projectId))
			.andExpect(jsonPath("$.data.name").value("성수동 집"))
			.andExpect(jsonPath("$.data.ownerDisplayName").value("소유자"))
			.andExpect(jsonPath("$.data.role").value("EDITOR"))
			.andExpect(jsonPath("$.data.passwordRequired").value(false))
			.andExpect(jsonPath("$.data.joinedRole").doesNotExist());

		join(guest, code, null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("EDITOR"))
			.andExpect(jsonPath("$.data.joined").value(true));
		mockMvc.perform(get("/api/projects/{id}", projectId).with(login(guest)))
			.andExpect(jsonPath("$.data.role").value("EDITOR"));

		// 다시 들어와도 한 번만 참여하고, 소유자는 링크로 역할이 바뀌지 않는다.
		join(guest, code, null).andExpect(jsonPath("$.data.joined").value(false));
		join(owner, code, null).andExpect(jsonPath("$.data.role").value("OWNER"));
		assertThat(memberCount()).isEqualTo(1);
	}

	@Test
	void keepsExistingRoleWhenMemberOpensLinkAgain() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":false}");
		projectMemberRepository.insert(projectId, guest.getId(), ProjectRole.VIEWER);

		join(guest, code, null)
			.andExpect(jsonPath("$.data.role").value("VIEWER"))
			.andExpect(jsonPath("$.data.joined").value(false));
	}

	@Test
	void hidesNameAndRequiresPasswordWhenLinkHasPassword() throws Exception {
		String code = saveLink("{\"role\":\"VIEWER\",\"passwordRequired\":true,\"password\":\"1234\"}");

		mockMvc.perform(get("/api/invites/{code}", code).with(login(guest)))
			.andExpect(jsonPath("$.data.name").doesNotExist())
			.andExpect(jsonPath("$.data.ownerDisplayName").value("소유자"))
			.andExpect(jsonPath("$.data.passwordRequired").value(true));
		join(guest, code, null).andExpect(status().isBadRequest());
		join(guest, code, "12a4").andExpect(status().isBadRequest());
		join(guest, code, "0000")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("INVITE_403"))
			.andExpect(jsonPath("$.error.message").value(containsString("4번 더 틀리면")));
		assertThat(memberCount()).isZero();

		join(guest, code, "1234")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("VIEWER"));
		mockMvc.perform(get("/api/invites/{code}", code).with(login(guest)))
			.andExpect(jsonPath("$.data.name").value("성수동 집"))
			.andExpect(jsonPath("$.data.joinedRole").value("VIEWER"));
	}

	@Test
	void locksAfterFiveWrongPasswordsUntilLockEnds() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true,\"password\":\"1234\"}");
		for (int attempt = 1; attempt < 5; attempt++) {
			join(guest, code, "0000").andExpect(status().isForbidden());
		}
		join(guest, code, "0000")
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.message").value(containsString("15분 뒤")));
		join(guest, code, "1234").andExpect(status().isTooManyRequests());
		// 다른 사람은 따로 센다.
		join(other, code, "1234").andExpect(status().isOk());

		jdbcTemplate.update("UPDATE project_invite_attempt SET locked_until = ?, updated_at = ? WHERE user_id = ?",
			java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(1),
			java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(16), guest.getId());
		join(guest, code, "1234").andExpect(status().isOk());
	}

	@Test
	void countsTriesSentAtTheSameTimeBeforeCheckingPassword() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true,\"password\":\"1234\"}");
		int tries = 12;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(tries);
		List<Future<String>> results = new ArrayList<>();
		try {
			for (int index = 0; index < tries; index++) {
				String password = String.format("%04d", index + 2000);
				results.add(executor.submit(() -> {
					start.await();
					try {
						inviteService.join(code, guest.getId(), password);
						return "JOINED";
					}
					catch (BusinessException exception) {
						return exception.getErrorCode().getCode();
					}
				}));
			}
			start.countDown();
			List<String> codes = new ArrayList<>();
			for (Future<String> result : results) {
				codes.add(result.get());
			}
			// 다섯 번째 시도에서 잠기므로 틀렸다는 답은 네 번을 넘지 않는다.
			assertThat(codes.stream().filter("INVITE_403"::equals).count()).isLessThanOrEqualTo(4);
			assertThat(codes).doesNotContain("JOINED");
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void keepsPasswordWhenOnlyRoleChangesAndClearsLockWhenPasswordChanges() throws Exception {
		saveLink("{\"role\":\"VIEWER\",\"passwordRequired\":true}", status().isBadRequest());
		String code = saveLink("{\"role\":\"VIEWER\",\"passwordRequired\":true,\"password\":\"1234\"}");
		for (int attempt = 0; attempt < 5; attempt++) {
			join(guest, code, "0000");
		}
		join(guest, code, "1234").andExpect(status().isTooManyRequests());

		saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true}");
		join(guest, code, "1234").andExpect(status().isTooManyRequests());

		saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true,\"password\":\"5678\"}");
		join(guest, code, "1234").andExpect(status().isForbidden());
		join(guest, code, "5678")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("EDITOR"));
	}

	@Test
	void rejectsOwnerRoleAndPasswordWithoutPasswordMode() throws Exception {
		saveLink("{\"role\":\"OWNER\",\"passwordRequired\":false}", status().isBadRequest());
		saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":false,\"password\":\"1234\"}", status().isBadRequest());
		saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true,\"password\":\"123\"}", status().isBadRequest());
		saveLink("{\"passwordRequired\":false}", status().isBadRequest());
	}

	@Test
	void renewingOrTurningOffLinkStopsOldLink() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":true,\"password\":\"1234\"}");
		String renewed = data(mockMvc.perform(post("/api/projects/{id}/invite-link/code", projectId)
			.with(login(owner)).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("EDITOR"))
			.andExpect(jsonPath("$.data.passwordRequired").value(true))).path("code").asString();
		assertThat(renewed).isNotEqualTo(code);
		mockMvc.perform(get("/api/invites/{code}", code).with(login(guest)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("INVITE_404"));

		mockMvc.perform(delete("/api/projects/{id}/invite-link", projectId).with(login(owner)).with(csrf()))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/invites/{code}", renewed).with(login(guest))).andExpect(status().isNotFound());
		join(guest, renewed, "1234").andExpect(status().isNotFound());
		mockMvc.perform(get("/api/projects/{id}/invite-link", projectId).with(login(owner)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").doesNotExist());
		mockMvc.perform(post("/api/projects/{id}/invite-link/code", projectId).with(login(owner)).with(csrf()))
			.andExpect(status().isNotFound());
	}

	@Test
	void hidesLinkOfDeletedProjectAndRejectsMalformedCode() throws Exception {
		String code = saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":false}");
		mockMvc.perform(get("/api/invites/{code}", "not-a-code").with(login(guest)))
			.andExpect(status().isNotFound());

		projectDeletionService.deleteProject(projectId, owner.getId());

		mockMvc.perform(get("/api/invites/{code}", code).with(login(guest))).andExpect(status().isNotFound());
		join(guest, code, null).andExpect(status().isNotFound());
	}

	@Test
	void onlyOwnerManagesLinkAndRoles() throws Exception {
		saveLink("{\"role\":\"EDITOR\",\"passwordRequired\":false}");
		projectMemberRepository.insert(projectId, guest.getId(), ProjectRole.EDITOR);

		mockMvc.perform(get("/api/projects/{id}/invite-link", projectId).with(login(guest)))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/projects/{id}/invite-link", projectId).with(login(guest)).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"EDITOR\",\"passwordRequired\":false}"))
			.andExpect(status().isForbidden());
		changeRole(guest, guest, "VIEWER").andExpect(status().isForbidden());
		mockMvc.perform(get("/api/projects/{id}/members", projectId).with(login(other)))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/projects/{id}/invite-link", projectId).with(login(other)))
			.andExpect(status().isForbidden());
	}

	@Test
	void listsMembersAndLetsOwnerChangeOrRemoveThem() throws Exception {
		projectMemberRepository.insert(projectId, guest.getId(), ProjectRole.EDITOR);
		projectMemberRepository.insert(projectId, other.getId(), ProjectRole.VIEWER);

		mockMvc.perform(get("/api/projects/{id}/members", projectId).with(login(other)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(3))
			.andExpect(jsonPath("$.data[0].userId").value(owner.getId()))
			.andExpect(jsonPath("$.data[0].role").value("OWNER"))
			.andExpect(jsonPath("$.data[0].joinedAt").doesNotExist())
			.andExpect(jsonPath("$.data[1].displayName").value("손님"));

		changeRole(owner, guest, "VIEWER")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[1].role").value("VIEWER"));
		changeRole(owner, owner, "VIEWER")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEMBER_409"));
		changeRole(owner, guest, "OWNER").andExpect(status().isBadRequest());

		// 참여자는 다른 사람을 내보낼 수 없지만 스스로 나갈 수는 있다.
		removeMember(guest, other).andExpect(status().isForbidden());
		removeMember(guest, owner).andExpect(status().isConflict());
		removeMember(guest, guest).andExpect(status().isOk());
		removeMember(owner, guest).andExpect(status().isNotFound());
		removeMember(owner, other).andExpect(status().isOk());
		assertThat(memberCount()).isZero();
		mockMvc.perform(get("/api/projects/{id}", projectId).with(login(other))).andExpect(status().isForbidden());
	}

	private String saveLink(String body) throws Exception {
		return data(saveLink(body, status().isOk())).path("code").asString();
	}

	private ResultActions saveLink(String body, org.springframework.test.web.servlet.ResultMatcher expected)
		throws Exception {
		return mockMvc.perform(put("/api/projects/{id}/invite-link", projectId)
				.with(login(owner)).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(expected);
	}

	private ResultActions join(AppUser user, String code, String password) throws Exception {
		String body = password == null ? "{}" : "{\"password\":\"" + password + "\"}";
		return mockMvc.perform(post("/api/invites/{code}/join", code).with(login(user)).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions changeRole(AppUser actor, AppUser target, String role) throws Exception {
		return mockMvc.perform(patch("/api/projects/{id}/members/{userId}", projectId, target.getId())
			.with(login(actor)).with(csrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"" + role + "\"}"));
	}

	private ResultActions removeMember(AppUser actor, AppUser target) throws Exception {
		return mockMvc.perform(delete("/api/projects/{id}/members/{userId}", projectId, target.getId())
			.with(login(actor)).with(csrf()));
	}

	private tools.jackson.databind.JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
	}

	private long memberCount() {
		Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM project_member", Long.class);
		return count == null ? 0 : count;
	}

	private org.springframework.test.web.servlet.request.RequestPostProcessor login(AppUser user) {
		return oauth2Login().oauth2User(new NaisaOAuth2User(user.getId(), user.getDisplayName(),
			Map.of("id", "test-" + user.getId()), List.of(new SimpleGrantedAuthority("ROLE_USER"))));
	}

	private AppUser completedUser(String name) {
		AppUser user = appUserRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		appUserRepository.completeSignup(user);
		return user;
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM project_invite_attempt");
		jdbcTemplate.update("DELETE FROM project_invite_link");
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
