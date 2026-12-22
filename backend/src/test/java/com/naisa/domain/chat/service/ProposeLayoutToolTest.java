package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

/** 화면의 suggestion.test.ts와 같은 예시 페이지(placement-suggestion.json)로 검사한다. */
class ProposeLayoutToolTest {

	private static final ObjectMapper MAPPER = JsonMapper.shared();
	private static final ChatTool.Context CONTEXT = new ChatTool.Context(1L, 2L);
	private ProposeLayoutTool tool;

	@BeforeEach
	void setUp() throws Exception {
		JsonNode fixture = MAPPER.readTree(getClass().getResourceAsStream("/placement-suggestion.json"));
		WorkspaceAiQueryService query = mock(WorkspaceAiQueryService.class);
		when(query.findPages(1L, 2L)).thenReturn(MAPPER.createArrayNode().add(fixture.get("page")));
		tool = new ProposeLayoutTool(query, (project, user) -> project == 1L && user == 2L
			? Optional.of(new MibtTasteLookup.Taste("내추럴 우드", "PROJECT"))
			: Optional.empty(), MAPPER);
	}

	private JsonNode call(String arguments) {
		return tool.execute(CONTEXT, MAPPER.readTree(arguments));
	}

	@Test
	void sendsTheCheckedSuggestionToTheScreenAndOnlyTheResultToTheModel() {
		JsonNode result = call("""
			{"pageId":"page-1","summary":"소파를 북쪽 벽에 붙여 문 앞을 비워요",
			 "moves":[{"furnitureId":"sofa","x":1999.6,"z":600.4,"rotation":180,"reason":"문이 열리는 자리를 비워요"}]}
			""");

		assertThat(result.get("accepted").booleanValue()).isTrue();
		assertThat(result.get("moves").intValue()).isEqualTo(1);
		JsonNode event = result.get(ChatTool.CLIENT_EVENT);
		assertThat(event.get("name").stringValue()).isEqualTo("suggestion");
		assertThat(event.get("data")).isEqualTo(MAPPER.readTree("""
			{"pageId":"page-1","summary":"소파를 북쪽 벽에 붙여 문 앞을 비워요","topic":"배치",
			 "moves":[{"furnitureId":"sofa","x":2000,"z":600,"rotation":180,"reason":"문이 열리는 자리를 비워요"}]}
			"""));
	}

	@Test
	void acceptsARotationWrittenAsADecimalOrExponentButNotAFraction() {
		String request = "{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":"
			+ "[{\"furnitureId\":\"sofa\",\"x\":2000,\"z\":600,\"rotation\":%s,\"reason\":\"\"}]}";
		for (String rotation : new String[] {"90.0", "9e1", "9.0E1"}) {
			JsonNode result = call(request.formatted(rotation));
			assertThat(result.get("accepted").booleanValue()).as(rotation).isTrue();
			JsonNode moved = result.get(ChatTool.CLIENT_EVENT).get("data").get("moves").get(0);
			assertThat(moved.get("rotation").isInt()).isTrue();
			assertThat(moved.get("rotation").intValue()).isEqualTo(90);
		}
		for (String rotation : new String[] {"90.5", "\"90\"", "true"}) {
			assertRejected(request.formatted(rotation), "1번째 가구의 회전");
		}
	}

	@Test
	void tellsTheModelWhyItWasRejectedSoItCanFixIt() {
		String move = "{\"furnitureId\":\"%s\",\"x\":2000,\"z\":600,\"rotation\":%d,\"reason\":\"\"}";
		assertRejected("{\"pageId\":\"other\",\"summary\":\"요약\",\"moves\":[" + move.formatted("sofa", 0) + "]}",
			"pageId가");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":[" + move.formatted("chair", 0) + "]}",
			"1번째 가구의 furnitureId");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":[" + move.formatted("sofa", 45) + "]}",
			"1번째 가구의 회전");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":["
			+ move.formatted("sofa", 0) + "," + move.formatted("sofa", 90) + "]}", "2번째 가구가 이미");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\" \",\"moves\":[" + move.formatted("sofa", 0) + "]}",
			"summary");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":[]}", "moves나 adds에");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":[],\"adds\":[]}", "moves나 adds에");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":["
			+ move.formatted("sofa", 0).replace("2000", "\"2000\"") + "]}", "1번째 가구의 x·z");
		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":["
			+ move.formatted("sofa", 0).replace("2000", "100001") + "]}", "1번째 가구의 x·z");
	}

	@Test
	void rejectsMoreMovesThanTheOutputBudgetAllows() {
		StringBuilder moves = new StringBuilder();
		for (int i = 0; i <= ProposeLayoutTool.MAX_MOVES; i++) {
			if (i > 0) moves.append(',');
			moves.append("{\"furnitureId\":\"sofa\",\"x\":0,\"z\":0,\"rotation\":0,\"reason\":\"\"}");
		}

		assertRejected("{\"pageId\":\"page-1\",\"summary\":\"요약\",\"moves\":[" + moves + "]}", "moves에는");
	}

	@Test
	void declaresAStrictSchemaWhereEveryFieldIsRequired() {
		JsonNode schema = tool.parameters();

		assertThat(schema.get("additionalProperties").booleanValue()).isFalse();
		assertThat(schema.get("required").valueStream().map(JsonNode::stringValue))
			.containsExactlyInAnyOrder("pageId", "summary", "topic", "mibtApplied", "moves", "adds");
		JsonNode add = schema.get("properties").get("adds").get("items");
		assertThat(add.get("required")).hasSize(add.get("properties").size());
		JsonNode move = schema.get("properties").get("moves").get("items");
		assertThat(move.get("required")).hasSize(move.get("properties").size());
	}

	private void assertRejected(String arguments, String reason) {
		JsonNode result = call(arguments);
		assertThat(result.get("accepted").booleanValue()).as(arguments).isFalse();
		assertThat(result.get("reason").stringValue()).as(arguments).startsWith(reason);
		assertThat(result.has(ChatTool.CLIENT_EVENT)).isFalse();
	}

	@Test
	void passesTheTopicSoTheScreenCanNameTheSuggestion() {
		JsonNode fengshui = call("""
			{"pageId":"page-1","summary":"침대 머리를 벽에 붙여요","topic":"풍수",
			 "moves":[{"furnitureId":"sofa","x":2000,"z":600,"rotation":180,"reason":"머리 뒤를 받쳐요"}]}
			""");
		JsonNode unknown = call("""
			{"pageId":"page-1","summary":"침대 머리를 벽에 붙여요","topic":"행운",
			 "moves":[{"furnitureId":"sofa","x":2000,"z":600,"rotation":180,"reason":""}]}
			""");

		assertThat(fengshui.get(ChatTool.CLIENT_EVENT).get("data").get("topic").stringValue()).isEqualTo("풍수");
		assertThat(unknown.get(ChatTool.CLIENT_EVENT).get("data").get("topic").stringValue()).isEqualTo("배치");
	}

	private static final String MIBT_REQUEST = """
		{"pageId":"page-1","summary":"원목 협탁을 창가로","topic":"배치","mibtApplied":%s,
		 "moves":[{"furnitureId":"sofa","x":2000,"z":600,"rotation":0,"reason":""}]}
		""";

	@Test
	void attachesTheMibtTasteOnlyWhenTheModelSaysItUsedIt() {
		JsonNode used = call(MIBT_REQUEST.formatted("true")).get(ChatTool.CLIENT_EVENT).get("data");
		JsonNode unused = call(MIBT_REQUEST.formatted("false")).get(ChatTool.CLIENT_EVENT).get("data");

		assertThat(used.get("mibt")).isEqualTo(MAPPER.readTree("""
			{"name":"내추럴 우드","source":"PROJECT"}
			"""));
		assertThat(unused.has("mibt")).isFalse();
	}

	@Test
	void dropsTheTasteAndWarnsTheModelWhenThereIsNoMibtResult() throws Exception {
		JsonNode fixture = MAPPER.readTree(getClass().getResourceAsStream("/placement-suggestion.json"));
		WorkspaceAiQueryService query = mock(WorkspaceAiQueryService.class);
		when(query.findPages(1L, 2L)).thenReturn(MAPPER.createArrayNode().add(fixture.get("page")));
		ProposeLayoutTool noResult = new ProposeLayoutTool(query, (project, user) -> Optional.empty(), MAPPER);

		JsonNode result = noResult.execute(CONTEXT, MAPPER.readTree(MIBT_REQUEST.formatted("true")));

		assertThat(result.get(ChatTool.CLIENT_EVENT).get("data").has("mibt")).isFalse();
		assertThat(result.get("note").stringValue()).contains("취향을 반영했다고 말하지 마세요");
	}

	private static final String ADD_REQUEST = """
		{"pageId":"page-1","summary":"침대와 협탁을 새로 놓아요","topic":"배치","mibtApplied":false,"moves":[],
		 "adds":[%s]}
		""";
	private static final String BED = """
		{"kind":"bed","name":" 퀸 침대 ","width":1600.4,"depth":2100,"height":1000,"x":1200,"z":1500,"rotation":90,
		 "reason":"문 열리는 쪽을 피해 안쪽 벽에 붙여요"}""";

	@Test
	void placesNewFurnitureWhenTheUserLeftItToNaisa() {
		JsonNode result = call(ADD_REQUEST.formatted(BED));

		assertThat(result.get("accepted").booleanValue()).isTrue();
		assertThat(result.get("adds").intValue()).isEqualTo(1);
		JsonNode data = result.get(ChatTool.CLIENT_EVENT).get("data");
		assertThat(data.get("moves")).isEmpty();
		assertThat(data.get("adds")).isEqualTo(MAPPER.readTree("""
			[{"kind":"bed","name":"퀸 침대","width":1600,"depth":2100,"height":1000,"x":1200,"z":1500,"rotation":90,
			  "reason":"문 열리는 쪽을 피해 안쪽 벽에 붙여요"}]
			"""));
	}

	@Test
	void leavesAddsOutWhenOnlyExistingFurnitureMoves() {
		JsonNode data = call(MIBT_REQUEST.formatted("false")).get(ChatTool.CLIENT_EVENT).get("data");

		assertThat(data.has("adds")).isFalse();
	}

	@Test
	void rejectsNewFurnitureTheSaveFormatWouldRefuse() {
		assertRejected(ADD_REQUEST.formatted(BED.replace("\"bed\"", "\"piano\"")), "새 가구 1번의 kind");
		assertRejected(ADD_REQUEST.formatted(BED.replace(" 퀸 침대 ", "가".repeat(31))), "새 가구 1번의 name");
		assertRejected(ADD_REQUEST.formatted(BED.replace("1600.4", "0")), "새 가구 1번의 width");
		assertRejected(ADD_REQUEST.formatted(BED.replace("2100", "10001")), "새 가구 1번의 depth");
		assertRejected(ADD_REQUEST.formatted(BED.replace("\"x\":1200", "\"x\":\"1200\"")), "새 가구 1번의 x·z");
		assertRejected(ADD_REQUEST.formatted(BED.replace("90,", "45,")), "새 가구 1번의 회전");
		assertRejected(ADD_REQUEST.formatted(String.join(",", java.util.Collections.nCopies(ProposeLayoutTool.MAX_ADDS + 1, BED))),
			"adds에는");
	}

	@Test
	void offersOnlyTheFurnitureKindsTheSaveFormatAccepts() {
		JsonNode kinds = tool.parameters().get("properties").get("adds").get("items").get("properties").get("kind").get("enum");

		assertThat(kinds.valueStream().map(JsonNode::stringValue))
			.containsExactlyInAnyOrderElementsOf(com.naisa.domain.workspace.domain.FurnitureKinds.ALL);
	}
}
