package com.naisa.domain.chat.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatMessageStatus;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.service.ChatTool;
import com.naisa.domain.chat.service.ChatToolAccessService;
import com.naisa.domain.chat.service.ChatToolRegistry;
import com.naisa.domain.chat.service.FurnitureLayoutTool;
import com.naisa.domain.chat.service.InteriorSystemPrompt;
import com.naisa.domain.chat.service.ProposeLayoutTool;
import com.naisa.domain.chat.service.SearchKnowledgeTool;
import com.naisa.domain.chat.service.SpaceDimensionsTool;
import com.naisa.domain.knowledge.integration.EmbeddingClient;
import com.naisa.domain.knowledge.integration.GmsEmbeddingClient;
import com.naisa.domain.knowledge.integration.KnowledgeProperties;
import com.naisa.domain.knowledge.repository.KnowledgeEmbeddingRepository;
import com.naisa.domain.knowledge.service.KnowledgeSearchService;
import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

/**
 * 실제 GMS로 풍수 상담 흐름을 확인한다(호출 비용이 있어 NAISA_AI_EVAL=true와 GMS_KEY가 있을 때만).
 * 모델 답은 매번 달라서 문장은 사람이 읽고, 여기서는 Tool 호출 순서·이벤트·토큰처럼 구조만 검사한다.
 */
@EnabledIfEnvironmentVariable(named = "NAISA_AI_EVAL", matches = "true")
class RagChatEvalTest {
	private static final ObjectMapper MAPPER = JsonMapper.shared();

	private static final String PAGE = """
		{"id":"page-1","name":"우리 집","wallpaper":"ivory","north":%s,
		 "rooms":[
		  {"id":"living","name":"거실","x":0,"z":0,"width":4000,"depth":3500,"height":2300,
		   "openings":[{"type":"door","wall":"south","offset":1500,"width":900},{"type":"window","wall":"north","offset":800,"width":2400}]},
		  {"id":"bed","name":"침실","x":4120,"z":0,"width":3200,"depth":3500,"height":2300,
		   "openings":[{"type":"door","wall":"west","offset":2400,"width":900},{"type":"window","wall":"east","offset":900,"width":1600}]}],
		 "furniture":[
		  {"id":"sofa","name":"소파","kind":"sofa","width":2000,"depth":900,"height":800,"x":2000,"z":3000,"rotation":0},
		  {"id":"tv","name":"TV장","kind":"tv","width":1800,"depth":400,"height":500,"x":2000,"z":300,"rotation":180},
		  {"id":"bedframe","name":"침대","kind":"bed","width":1500,"depth":2000,"height":400,"x":5000,"z":2400,"rotation":180},
		  {"id":"desk","name":"책상","kind":"desk","width":1200,"depth":600,"height":720,"x":6700,"z":800,"rotation":270}]}
		""";

	private record Run(String answer, List<String> tools, List<AiModelClient.Event> events, AiModelClient.Answer usage) {
		@Override public String toString() {
			return "tools=" + tools + " events=" + events.stream().map(AiModelClient.Event::name).toList()
				+ " input=" + usage.inputTokens() + " rounds=" + usage.roundInputTokens() + " output=" + usage.outputTokens()
				+ "\n" + answer;
		}
	}

	private Run ask(String question, String north, Function<KnowledgeSearchService, KnowledgeSearchService> search) {
		AiProperties ai = new AiProperties();
		ai.setApiKey(System.getenv("GMS_KEY"));
		ai.setMaxOutputTokens(2_000);
		JsonNode page = MAPPER.readTree(PAGE.formatted(north));
		WorkspaceAiQueryService workspace = mock(WorkspaceAiQueryService.class);
		when(workspace.findPages(any(), any())).thenReturn(MAPPER.createArrayNode().add(page));
		when(workspace.findSpaces(any(), any())).thenReturn(spaces(page));
		when(workspace.findLayout(any(), any())).thenReturn(layout(page));

		EmbeddingClient embedding = new GmsEmbeddingClient(ai, new KnowledgeProperties(), MAPPER);
		KnowledgeSearchService realSearch = new KnowledgeSearchService(new KnowledgeProperties(), embedding, memory());
		List<String> called = new ArrayList<>();
		List<ChatTool> tools = List.of(
			recording(new SearchKnowledgeTool(search.apply(realSearch), MAPPER), called),
			recording(new SpaceDimensionsTool(workspace), called),
			recording(new FurnitureLayoutTool(workspace), called),
			recording(new ProposeLayoutTool(workspace, (project, user) -> java.util.Optional.empty(), MAPPER), called));
		ChatToolAccessService access = mock(ChatToolAccessService.class);
		when(access.authorizedContext(any(), any())).thenReturn(new ChatTool.Context(1L, 2L));
		GmsResponsesClient client = new GmsResponsesClient(ai, new ChatToolRegistry(tools, MAPPER), access,
			new InteriorSystemPrompt(), MAPPER);

		List<AiModelClient.Event> events = new ArrayList<>();
		ChatMessage message = new ChatMessage(1L, ChatRole.USER, ChatMessageStatus.COMPLETED, "r", null, question, null, null,
			LocalDateTime.now());
		AiModelClient.Answer answer = client.generate(new AiModelClient.Request(1L, 2L, List.of(message)), delta -> { },
			events::add);
		Run run = new Run(answer.content(), called, events, answer);
		System.out.println("[ai-eval] Q: " + question + "\n" + run + "\n");
		return run;
	}

	@Test
	void fengshuiQuestionUsesEvidenceAndSendsAPreview() {
		Run run = ask("풍수적으로 침대랑 소파 위치 괜찮아? 더 좋은 배치로 옮겨서 미리보기 보여줘.", "0", Function.identity());

		assertThat(run.tools()).contains("search_knowledge", "propose_layout");
		assertThat(run.events()).extracting(AiModelClient.Event::name).contains("sources", "suggestion");
		JsonNode suggestion = run.events().stream().filter(event -> event.name().equals("suggestion")).findFirst()
			.orElseThrow().data();
		assertThat(suggestion.get("topic").stringValue()).isEqualTo("풍수");
		assertThat(run.usage().maxRoundInputTokens()).as("요청 하나의 입력 토큰").isLessThanOrEqualTo(8_000);
	}

	private static JsonNode suggestionOf(Run run) {
		return run.events().stream().filter(event -> event.name().equals("suggestion")).findFirst().orElseThrow().data();
	}

	@Test
	void layoutRecommendationOnlyMovesTheFurnitureAlreadyPlaced() {
		Run run = ask("가구 배치 추천: 지금 페이지에 있는 가구만 써서 더 나은 배치 조합을 추천해 줘. 새 가구는 넣지 마.", "0",
			Function.identity());

		assertThat(run.tools()).contains("propose_layout");
		JsonNode suggestion = suggestionOf(run);
		assertThat(suggestion.get("moves")).isNotEmpty();
		assertThat(suggestion.has("adds")).as("기존 가구만 옮긴다").isFalse();
	}

	@Test
	void helpingInsteadPlacesNewFurnitureAwayFromDoorsAndWindows() {
		Run run = ask("남이사 대신 도와주기: 방 크기와 창문·문 위치, 문이 열리는 방향을 고려해서 필요한 가구를 직접 골라 넣고 배치까지 해 줘.",
			"0", Function.identity());

		assertThat(run.tools()).contains("get_space_dimensions", "propose_layout");
		JsonNode adds = suggestionOf(run).get("adds");
		assertThat(adds).as("새 가구를 놓는다").isNotNull().isNotEmpty();
		assertThat(run.usage().maxRoundInputTokens()).as("요청 하나의 입력 토큰").isLessThanOrEqualTo(8_000);
	}

	@Test
	void doesNotMakeUpRulesThatAreNotInTheDocuments() {
		Run run = ask("현공풍수 비성반으로 올해 우리 집 재물운 방위를 계산해줘.", "0", Function.identity());

		assertThat(run.tools()).contains("search_knowledge");
		assertThat(run.answer()).containsAnyOf("전문가", "어렵", "모르", "확인할 수 없", "문서에", "드리기 어려");
	}

	@Test
	void answersEvenWhenSearchBreaks() {
		KnowledgeSearchService broken = mock(KnowledgeSearchService.class);
		when(broken.search(any())).thenThrow(new IllegalStateException("DB 장애"));

		Run run = ask("현관에 거울 두면 안 좋아?", "0", ignored -> broken);

		assertThat(run.answer()).isNotBlank();
		assertThat(run.events()).extracting(AiModelClient.Event::name).doesNotContain("sources");
	}

	@Test
	void asksForTheDirectionWhenItIsUnknown() {
		Run run = ask("우리 집 침대 머리를 동쪽으로 두려면 어떻게 돌려야 해?", "null", Function.identity());

		assertThat(run.tools()).contains("get_space_dimensions");
		assertThat(run.answer()).containsAnyOf("방향", "북쪽", "어느 쪽");
	}

	private static ChatTool recording(ChatTool tool, List<String> called) {
		return new ChatTool() {
			@Override public String name() { return tool.name(); }
			@Override public String description() { return tool.description(); }
			@Override public JsonNode parameters() { return tool.parameters(); }
			@Override public JsonNode execute(Context context) { called.add(tool.name()); return tool.execute(context); }
			@Override public JsonNode execute(Context context, JsonNode arguments) {
				called.add(tool.name());
				return tool.execute(context, arguments);
			}
		};
	}

	private static KnowledgeEmbeddingRepository memory() {
		java.util.Map<String, String> rows = new java.util.concurrent.ConcurrentHashMap<>();
		return new KnowledgeEmbeddingRepository() {
			@Override public List<StoredEmbedding> findByModel(String model) {
				return rows.entrySet().stream().map(entry -> new StoredEmbedding(entry.getKey(), entry.getValue())).toList();
			}
			@Override public int insertIfAbsent(String hash, String model, int dimensions, String vector, LocalDateTime at) {
				return rows.putIfAbsent(hash, vector) == null ? 1 : 0;
			}
		};
	}

	/** WorkspaceAiQueryService.findSpaces와 같은 모양 */
	private static ObjectNode spaces(JsonNode page) {
		ObjectNode result = MAPPER.createObjectNode().put("unit", "mm");
		ObjectNode out = result.putArray("pages").addObject().put("id", "page-1").put("name", "우리 집");
		if (page.get("north").isNumber()) out.put("north", page.get("north").doubleValue());
		else out.put("northUnknown", true);
		out.set("rooms", page.get("rooms").deepCopy());
		result.put("notAvailable", false);
		return result;
	}

	/** WorkspaceAiQueryService.findLayout과 같은 모양(간섭은 생략) */
	private static ObjectNode layout(JsonNode page) {
		ObjectNode result = MAPPER.createObjectNode().put("dimensionUnit", "mm").put("rotationUnit", "degree");
		ObjectNode out = result.putArray("pages").addObject().put("id", "page-1").put("name", "우리 집");
		ArrayNode furniture = out.putArray("furniture");
		for (JsonNode item : page.get("furniture")) {
			ObjectNode copy = (ObjectNode) item.deepCopy();
			copy.put("room", item.get("x").doubleValue() > 4120 ? "침실" : "거실");
			furniture.add(copy);
		}
		result.put("notAvailable", false);
		return result;
	}
}
