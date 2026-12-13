package com.naisa.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.service.ChatTool;
import com.naisa.domain.chat.service.ChatToolRegistry;
import com.naisa.domain.chat.service.MyMibtTool;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ChatIntegrationTest.FakeAiConfiguration.class)
class ChatIntegrationTest {
	@Autowired MockMvc mockMvc;
	@Autowired ProjectService projectService;
	@Autowired ProjectMemberRepository memberRepository;
	@Autowired AppUserRepository userRepository;
	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired FakeAiModelClient fakeAi;
	@Autowired ChatToolRegistry toolRegistry;
	@Autowired MyMibtTool mibtTool;

	private AppUser owner;
	private AppUser member;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		fakeAi.mode = FakeAiModelClient.Mode.SUCCESS;
		owner = completedUser("대화 소유자");
		member = completedUser("프로젝트 참여자");
		projectId = projectService.createProject(owner.getId(), "성수동 집", LocalDate.of(2027, 3, 1),
			"서울 성동구", UUID.randomUUID().toString()).id();
		memberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
	}

	@AfterEach
	void tearDown() { cleanDatabase(); }

	@Test
	void createsListsStreamsAndLoadsConversationHistory() throws Exception {
		Long conversationId = createConversation(owner);
		mockMvc.perform(get("/api/projects/{projectId}/ai/conversations", projectId)
				.with(oauth2Login().oauth2User(principal(owner))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].id").value(conversationId));

		MvcResult pending = mockMvc.perform(post(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages:stream", projectId, conversationId)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"소파 배치를 추천해 줘\"}"))
			.andExpect(request().asyncStarted())
			.andReturn();
		mockMvc.perform(asyncDispatch(pending))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("event:message")))
			.andExpect(content().string(containsString("event:done")));

		mockMvc.perform(get(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages", projectId, conversationId)
				.with(oauth2Login().oauth2User(principal(owner))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content.length()").value(2))
			.andExpect(jsonPath("$.data.content[0].role").value("USER"))
			.andExpect(jsonPath("$.data.content[1].role").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.content[1].content").value("추천입니다"))
			.andExpect(jsonPath("$.data.content[1].inputTokens").value(12));
	}

	@Test
	void rejectsAnotherProjectMemberFromOwnedConversation() throws Exception {
		Long conversationId = createConversation(owner);
		mockMvc.perform(get(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages", projectId, conversationId)
				.with(oauth2Login().oauth2User(principal(member))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AI_403"));
	}

	@Test
	void timeoutEmitsErrorAndDoesNotSaveAssistantMessage() throws Exception {
		Long conversationId = createConversation(owner);
		fakeAi.mode = FakeAiModelClient.Mode.TIMEOUT;
		MvcResult pending = mockMvc.perform(post(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages:stream", projectId, conversationId)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"질문\"}"))
			.andExpect(request().asyncStarted()).andReturn();
		mockMvc.perform(asyncDispatch(pending))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("AI_TIMEOUT")));
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ? AND role = 'ASSISTANT'",
			Long.class, conversationId)).isZero();
	}

	@Test
	void toolRegistryRejectsCallerControlledScopeAndMibtMissingIsExplicit() {
		assertThatThrownBy(() -> toolRegistry.execute("get_project", "{\"projectId\":999}",
			new ChatTool.Context(projectId, owner.getId())))
			.isInstanceOf(BusinessException.class)
			.extracting(exception -> ((BusinessException) exception).getErrorCode())
			.isEqualTo(ErrorCode.AI_INVALID_REQUEST);
		JsonNode result = mibtTool.execute(new ChatTool.Context(projectId, owner.getId()));
		assertThat(result.get("available").booleanValue()).isFalse();
	}

	private Long createConversation(AppUser user) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/projects/{projectId}/ai/conversations", projectId)
				.with(oauth2Login().oauth2User(principal(user))).with(csrf()))
			.andExpect(status().isCreated()).andReturn();
		return ((Number) com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id"))
			.longValue();
	}

	private AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	private NaisaOAuth2User principal(AppUser user) {
		return new NaisaOAuth2User(user.getId(), user.getDisplayName(), Map.of("id", "test-" + user.getId()),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM ai_message");
		jdbcTemplate.update("DELETE FROM ai_conversation");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("UPDATE app_user SET latest_mibt_result_id = NULL");
		jdbcTemplate.update("DELETE FROM mibt_result");
		jdbcTemplate.update("DELETE FROM app_user");
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class FakeAiConfiguration {
		@Bean @Primary FakeAiModelClient fakeAiModelClient() { return new FakeAiModelClient(); }
	}

	static class FakeAiModelClient implements AiModelClient {
		enum Mode { SUCCESS, TIMEOUT }
		volatile Mode mode = Mode.SUCCESS;
		@Override public Answer generate(Request request, Consumer<String> onDelta) {
			if (mode == Mode.TIMEOUT) throw new BusinessException(ErrorCode.AI_TIMEOUT);
			onDelta.accept("추천");
			onDelta.accept("입니다");
			return new Answer("추천입니다", 12, 4);
		}
	}
}
