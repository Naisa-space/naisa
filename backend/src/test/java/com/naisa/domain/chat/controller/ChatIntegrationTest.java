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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.service.ChatTool;
import com.naisa.domain.chat.service.ChatToolRegistry;
import com.naisa.domain.chat.service.ChatConversationService;
import com.naisa.domain.chat.service.MyMibtTool;
import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.domain.mibt.service.MibtScoringService;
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
@TestPropertySource(properties = {
	"naisa.ai.api-key=test-key",
	"naisa.ai.max-input-chars=2000",
	"naisa.ai.agent-timeout=100ms",
	"naisa.ai.stream-grace=500ms"
})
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
	@Autowired MibtResultService mibtResultService;
	@Autowired MibtCatalog mibtCatalog;
	@Autowired ChatConversationService conversationService;

	private AppUser owner;
	private AppUser member;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		fakeAi.mode = FakeAiModelClient.Mode.SUCCESS;
		fakeAi.calls.set(0);
		fakeAi.requests.clear();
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
				.content("{\"requestId\":\"00000000-0000-0000-0000-000000000001\",\"content\":\"소파 배치를 추천해 줘\"}"))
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
			.andExpect(jsonPath("$.data.content[0].status").value("COMPLETED"))
			.andExpect(jsonPath("$.data.content[0].requestId")
				.value("00000000-0000-0000-0000-000000000001"))
			.andExpect(jsonPath("$.data.content[1].role").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.content[1].replyToMessageId")
				.value(org.hamcrest.Matchers.greaterThan(0)))
			.andExpect(jsonPath("$.data.content[1].content").value("추천입니다"))
			.andExpect(jsonPath("$.data.content[1].inputTokens").value(12));
	}

	@Test
	void generalChatStreamsWithoutAProjectAndSavesNothing() throws Exception {
		MvcResult pending = mockMvc.perform(post("/api/ai/general/messages:stream")
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"현관 거울은 어디에 둬요?\","
					+ "\"history\":[{\"role\":\"USER\",\"content\":\"안녕\"},{\"role\":\"ASSISTANT\",\"content\":\"반가워요\"}]}"))
			.andExpect(request().asyncStarted())
			.andReturn();
		mockMvc.perform(asyncDispatch(pending))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("event:message")))
			.andExpect(content().string(containsString("event:done")));

		AiModelClient.Request sent = fakeAi.requests.getLast();
		assertThat(sent.general()).isTrue();
		assertThat(sent.history()).extracting(ChatMessage::getContent)
			.containsExactly("안녕", "반가워요", "현관 거울은 어디에 둬요?");
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ai_message", Integer.class)).isZero();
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
	void hidesWhetherAConversationExistsWithAi403() throws Exception {
		mockMvc.perform(get(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages", projectId, 999_999L)
				.with(oauth2Login().oauth2User(principal(owner))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AI_403"));
	}

	@Test
	void countsInternalWhitespaceInTheTwoThousandCharacterLimit() throws Exception {
		Long conversationId = createConversation(owner);
		stream(owner, conversationId, "00000000-0000-0000-0000-000000000007",
			"a".repeat(1001) + " ".repeat(1000) + "b")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("AI_400"));
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ?", Long.class, conversationId)).isZero();
	}

	@Test
	void timeoutEmitsErrorAndDoesNotSaveAssistantMessage() throws Exception {
		Long conversationId = createConversation(owner);
		fakeAi.mode = FakeAiModelClient.Mode.TIMEOUT;
		MvcResult pending = mockMvc.perform(post(
				"/api/projects/{projectId}/ai/conversations/{conversationId}/messages:stream", projectId, conversationId)
				.with(oauth2Login().oauth2User(principal(owner))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"requestId\":\"00000000-0000-0000-0000-000000000002\",\"content\":\"질문\"}"))
			.andExpect(request().asyncStarted()).andReturn();
		mockMvc.perform(asyncDispatch(pending))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("AI_TIMEOUT")));
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ? AND role = 'ASSISTANT'",
			Long.class, conversationId)).isZero();
	}

	@Test
	void agentDeadlineEmitsOneTerminalErrorAndCancelsTheGeneration() throws Exception {
		Long conversationId = createConversation(owner);
		fakeAi.mode = FakeAiModelClient.Mode.BLOCK;
		MvcResult pending = stream(owner, conversationId, "00000000-0000-0000-0000-000000000003", "질문")
			.andExpect(request().asyncStarted()).andReturn();
		MvcResult completed = mockMvc.perform(asyncDispatch(pending)).andExpect(status().isOk()).andReturn();
		String body = completed.getResponse().getContentAsString();
		assertThat(body).contains("AI_TIMEOUT");
		assertThat(occurrences(body, "event:error")).isEqualTo(1);
		assertThat(body).doesNotContain("event:done");
		assertThat(jdbcTemplate.queryForObject(
			"SELECT status FROM ai_message WHERE conversation_id = ? AND role = 'USER'",
			String.class, conversationId)).isEqualTo("FAILED");
	}

	@Test
	void rejectsConcurrentQuestionsAndKeepsTheFirstHistoryBoundary() throws Exception {
		Long conversationId = createConversation(owner);
		fakeAi.mode = FakeAiModelClient.Mode.BLOCK;
		MvcResult first = stream(owner, conversationId, "00000000-0000-0000-0000-000000000004", "first")
			.andExpect(request().asyncStarted()).andReturn();
		long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
		while (fakeAi.calls.get() == 0 && System.nanoTime() < deadline) Thread.sleep(10);

		stream(owner, conversationId, "00000000-0000-0000-0000-000000000005", "second")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("AI_409"));
		mockMvc.perform(asyncDispatch(first)).andExpect(status().isOk());
		assertThat(fakeAi.requests.getFirst().history()).extracting(ChatMessage::getContent)
			.containsExactly("first");
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ? AND role = 'USER'",
			Long.class, conversationId)).isOne();
	}

	@Test
	void replayingACompletedRequestDoesNotDuplicateMessagesOrModelCalls() throws Exception {
		Long conversationId = createConversation(owner);
		String requestId = "00000000-0000-0000-0000-000000000006";
		MvcResult first = stream(owner, conversationId, requestId, "same question")
			.andExpect(request().asyncStarted()).andReturn();
		mockMvc.perform(asyncDispatch(first)).andExpect(status().isOk());
		MvcResult replay = stream(owner, conversationId, requestId, "same question")
			.andExpect(request().asyncStarted()).andReturn();
		mockMvc.perform(asyncDispatch(replay))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("event:done")));

		assertThat(fakeAi.calls).hasValue(1);
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ?", Long.class, conversationId)).isEqualTo(2);
	}

	@Test
	void retriesAStaleProcessingRequestWithoutDuplicatingTheQuestion() throws Exception {
		Long conversationId = createConversation(owner);
		String requestId = "00000000-0000-0000-0000-000000000008";
		ChatConversationService.RequestStart first = conversationService.beginRequest(
			projectId, conversationId, owner.getId(), requestId, "recover me");
		jdbcTemplate.update("UPDATE ai_message SET created_at = ? WHERE id = ?",
			java.sql.Timestamp.valueOf(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(3)),
			first.question().getId());

		ChatConversationService.RequestStart retried = conversationService.beginRequest(
			projectId, conversationId, owner.getId(), requestId, "recover me");

		assertThat(retried.question().getId()).isEqualTo(first.question().getId());
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM ai_message WHERE conversation_id = ?", Long.class, conversationId)).isOne();
		assertThat(jdbcTemplate.queryForObject(
			"SELECT status FROM ai_message WHERE id = ?", String.class, first.question().getId()))
			.isEqualTo("PROCESSING");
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

	@Test
	void mibtToolUsesOnlyTheAuthenticatedUsersLatestCompletedResult() {
		var ownerResult = mibtResultService.submit(owner.getId(), MibtMode.QUICK, "quick-v1", mibtAnswers(0));
		mibtResultService.submit(member.getId(), MibtMode.QUICK, "quick-v1", mibtAnswers(1));

		JsonNode result = mibtTool.execute(new ChatTool.Context(projectId, owner.getId()));

		assertThat(result.get("available").booleanValue()).isTrue();
		assertThat(result.get("resultType").textValue()).isEqualTo(ownerResult.result().getResultType());
		assertThat(result.get("name").textValue()).isNotBlank();
		assertThat(result.get("keywords").isArray()).isTrue();
	}

	private Long createConversation(AppUser user) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/projects/{projectId}/ai/conversations", projectId)
				.with(oauth2Login().oauth2User(principal(user))).with(csrf()))
			.andExpect(status().isCreated()).andReturn();
		return ((Number) com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id"))
			.longValue();
	}

	private org.springframework.test.web.servlet.ResultActions stream(AppUser user, Long conversationId,
		String requestId, String content) throws Exception {
		return mockMvc.perform(post(
			"/api/projects/{projectId}/ai/conversations/{conversationId}/messages:stream", projectId, conversationId)
			.with(oauth2Login().oauth2User(principal(user))).with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"requestId\":\"" + requestId + "\",\"content\":\"" + content + "\"}"));
	}

	private static int occurrences(String value, String search) {
		return (value.length() - value.replace(search, "").length()) / search.length();
	}

	private AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	private List<MibtScoringService.Answer> mibtAnswers(int optionIndex) {
		return mibtCatalog.questions(MibtMode.QUICK).stream()
			.map(question -> new MibtScoringService.Answer(
				question.id(), question.options().get(optionIndex).id()))
			.toList();
	}

	private NaisaOAuth2User principal(AppUser user) {
		return new NaisaOAuth2User(user.getId(), user.getDisplayName(), Map.of("id", "test-" + user.getId()),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM ai_message WHERE reply_to_message_id IS NOT NULL");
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
		enum Mode { SUCCESS, TIMEOUT, BLOCK }
		volatile Mode mode = Mode.SUCCESS;
		final AtomicInteger calls = new AtomicInteger();
		final CopyOnWriteArrayList<Request> requests = new CopyOnWriteArrayList<>();
		@Override public Answer generate(Request request, Consumer<String> onDelta) {
			calls.incrementAndGet();
			requests.add(request);
			if (mode == Mode.TIMEOUT) throw new BusinessException(ErrorCode.AI_TIMEOUT);
			if (mode == Mode.BLOCK) {
				try { Thread.sleep(10_000); }
				catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					throw new BusinessException(ErrorCode.AI_PROVIDER_ERROR);
				}
			}
			onDelta.accept("추천");
			onDelta.accept("입니다");
			return new Answer("추천입니다", 12, 4);
		}
	}
}
