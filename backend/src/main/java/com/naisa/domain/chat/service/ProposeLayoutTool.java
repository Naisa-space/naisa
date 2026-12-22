package com.naisa.domain.chat.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.workspace.domain.FurnitureKinds;
import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

/**
 * 배치 추천을 편집 화면 미리보기로 보낸다. 배치를 바꾸지 않는다.
 * 형식은 docs/07_API_SPEC.md "AI 배치 추천 형식"과 화면의 readSuggestion이 같이 따른다.
 */
@Component
public class ProposeLayoutTool implements ChatTool {
	public static final String NAME = "propose_layout";
	public static final String EVENT = "suggestion";
	/** 한 번 답변에 옮기는 가구. 출력 토큰 한도(기본 2,000)에서 이유까지 쓸 수 있는 개수다. */
	static final int MAX_MOVES = 10;
	static final int SUMMARY_MAX = 200;
	static final int REASON_MAX = 100;
	/** "남이사 대신 도와주기"로 새로 놓는 가구. 출력 토큰 한도 안에서 이유까지 쓸 수 있는 개수다. */
	static final int MAX_ADDS = 8;
	static final int NAME_MAX = 30;
	/** 가구 한 변의 상한(mm). 방보다 큰 가구는 잘못 만든 값으로 본다. */
	static final double SIZE_MAX = 10_000;
	/** 가구 종류. 모델이 enum에서 고르고, 서버는 저장 형식(PageContent)과 같은 목록으로 다시 검사한다. */
	static final List<String> KINDS = FurnitureKinds.ALL.stream().sorted().toList();
	private static final Set<Integer> ROTATIONS = Set.of(0, 90, 180, 270);
	/** 추천의 주제. 화면이 "AI 추천 · 풍수"처럼 추천안 이름을 짓는 데 쓴다. */
	static final List<String> TOPICS = List.of("배치", "풍수", "동선", "채광", "수납");
	/** 화면(readSuggestion)과 같은 한도. 서버가 받은 것을 화면이 거절하지 않게 한다. */
	private static final double POSITION_MAX = 100_000;

	private final WorkspaceAiQueryService workspaceQueryService;
	private final MibtTasteLookup mibtTasteLookup;
	private final ObjectMapper objectMapper;
	private final JsonNode parameters;

	public ProposeLayoutTool(WorkspaceAiQueryService workspaceQueryService, MibtTasteLookup mibtTasteLookup,
		ObjectMapper objectMapper) {
		this.workspaceQueryService = workspaceQueryService;
		this.mibtTasteLookup = mibtTasteLookup;
		this.objectMapper = objectMapper;
		this.parameters = schema(objectMapper);
	}

	@Override public String name() { return NAME; }
	@Override public String description() {
		return "가구 배치 추천을 편집 화면 미리보기로 보냅니다(배치는 바뀌지 않음). moves에는 기존 가구를 옮길 위치를 최대 "
			+ MAX_MOVES + "개(먼저 get_furniture_layout으로 id 확인), adds에는 새로 놓을 가구를 최대 " + MAX_ADDS
			+ "개 넣습니다. adds는 사용자가 새 가구까지 맡겼을 때만 쓰고, 흔한 제품 크기(mm)와 문·창문 위치를 지키세요.";
	}

	@Override public JsonNode parameters() { return parameters; }

	@Override
	public JsonNode execute(Context context) {
		throw new IllegalStateException(NAME + "는 인자와 함께 불러야 합니다.");
	}

	@Override
	public JsonNode execute(Context context, JsonNode arguments) {
		String pageId = text(arguments, "pageId");
		JsonNode page = null;
		for (JsonNode candidate : workspaceQueryService.findPages(context.projectId(), context.userId())) {
			if (pageId != null && pageId.equals(text(candidate, "id"))) page = candidate;
		}
		if (page == null) return rejected("pageId가 이 워크스페이스의 페이지가 아니에요. get_furniture_layout의 페이지 id를 쓰세요.");

		String summary = text(arguments, "summary");
		if (summary == null || summary.isBlank() || summary.length() > SUMMARY_MAX) {
			return rejected("summary는 " + SUMMARY_MAX + "자 이하로 써 주세요.");
		}
		JsonNode moves = arguments.get("moves");
		if (moves == null || !moves.isArray() || moves.size() > MAX_MOVES) {
			return rejected("moves에는 옮길 가구를 " + MAX_MOVES + "개까지 넣어 주세요.");
		}
		JsonNode adds = arguments.get("adds");
		if (adds == null || adds.isNull()) adds = objectMapper.createArrayNode();
		if (!adds.isArray() || adds.size() > MAX_ADDS) {
			return rejected("adds에는 새 가구를 " + MAX_ADDS + "개까지 넣어 주세요.");
		}
		if (moves.isEmpty() && adds.isEmpty()) return rejected("moves나 adds에 가구를 하나 이상 넣어 주세요.");
		Set<String> furnitureIds = new HashSet<>();
		for (JsonNode item : array(page.get("furniture"))) {
			String id = text(item, "id");
			if (id != null) furnitureIds.add(id);
		}
		Set<String> seen = new HashSet<>();
		ArrayNode accepted = objectMapper.createArrayNode();
		for (int index = 0; index < moves.size(); index++) {
			JsonNode move = moves.get(index);
			String label = (index + 1) + "번째 가구";
			String furnitureId = text(move, "furnitureId");
			if (furnitureId == null || !furnitureIds.contains(furnitureId)) {
				return rejected(label + "의 furnitureId가 이 페이지에 없어요.");
			}
			if (!seen.add(furnitureId)) return rejected(label + "가 이미 앞에서 옮긴 가구예요.");
			JsonNode x = move.get("x");
			JsonNode z = move.get("z");
			if (!position(x) || !position(z)) return rejected(label + "의 x·z가 올바른 mm 값이 아니에요.");
			Integer rotation = rotation(move.get("rotation"));
			if (rotation == null) return rejected(label + "의 회전은 0·90·180·270 중 하나여야 해요.");
			String reason = text(move, "reason");
			ObjectNode output = accepted.addObject()
				.put("furnitureId", furnitureId)
				.put("x", (int) Math.round(x.doubleValue()))
				.put("z", (int) Math.round(z.doubleValue()))
				.put("rotation", rotation);
			if (reason != null && !reason.isBlank()) {
				output.put("reason", reason.length() > REASON_MAX ? reason.substring(0, REASON_MAX) : reason);
			}
		}

		ArrayNode added = objectMapper.createArrayNode();
		for (int index = 0; index < adds.size(); index++) {
			JsonNode add = adds.get(index);
			String label = "새 가구 " + (index + 1) + "번";
			String kind = text(add, "kind");
			if (kind == null || !FurnitureKinds.ALL.contains(kind)) return rejected(label + "의 kind가 가구 종류가 아니에요.");
			String name = text(add, "name");
			if (name == null || name.isBlank() || name.strip().length() > NAME_MAX) {
				return rejected(label + "의 name은 " + NAME_MAX + "자 이하로 써 주세요.");
			}
			for (String field : new String[] {"width", "depth", "height"}) {
				JsonNode size = add.get(field);
				if (size == null || !size.isNumber() || !(size.doubleValue() >= 1) || size.doubleValue() > SIZE_MAX) {
					return rejected(label + "의 " + field + "는 1~" + (int) SIZE_MAX + "mm여야 해요.");
				}
			}
			if (!position(add.get("x")) || !position(add.get("z"))) return rejected(label + "의 x·z가 올바른 mm 값이 아니에요.");
			Integer rotation = rotation(add.get("rotation"));
			if (rotation == null) return rejected(label + "의 회전은 0·90·180·270 중 하나여야 해요.");
			ObjectNode output = added.addObject()
				.put("kind", kind)
				.put("name", name.strip())
				.put("width", (int) Math.round(add.get("width").doubleValue()))
				.put("depth", (int) Math.round(add.get("depth").doubleValue()))
				.put("height", (int) Math.round(add.get("height").doubleValue()))
				.put("x", (int) Math.round(add.get("x").doubleValue()))
				.put("z", (int) Math.round(add.get("z").doubleValue()))
				.put("rotation", rotation);
			String reason = text(add, "reason");
			if (reason != null && !reason.isBlank()) {
				output.put("reason", reason.length() > REASON_MAX ? reason.substring(0, REASON_MAX) : reason);
			}
		}

		String topic = text(arguments, "topic");
		ObjectNode suggestion = objectMapper.createObjectNode();
		suggestion.put("pageId", pageId);
		suggestion.put("topic", topic != null && TOPICS.contains(topic) ? topic : TOPICS.getFirst());
		suggestion.put("summary", summary.strip());
		suggestion.set("moves", accepted);
		if (!added.isEmpty()) suggestion.set("adds", added);
		// 모델이 취향을 반영했다고 해도 취향 이름은 서버가 MIBT 결과에서 다시 찾는다. 결과가 없으면 표시하지 않는다.
		JsonNode mibtApplied = arguments.get("mibtApplied");
		boolean mibtRequested = mibtApplied != null && mibtApplied.isBoolean() && mibtApplied.booleanValue();
		var taste = mibtRequested ? mibtTasteLookup.find(context.projectId(), context.userId()) : java.util.Optional.<MibtTasteLookup.Taste>empty();
		taste.ifPresent(found -> suggestion.putObject("mibt").put("name", found.name()).put("source", found.source()));
		ObjectNode result = objectMapper.createObjectNode();
		result.put("accepted", true);
		result.put("moves", accepted.size());
		result.put("adds", added.size());
		result.put("note", "편집 화면에 미리보기를 보냈어요. 사용자가 확인하고 적용합니다. 배치가 바뀌었다고 말하지 마세요."
			+ (mibtRequested && taste.isEmpty() ? " MIBT 결과가 없어 취향 반영 표시는 뺐어요. 취향을 반영했다고 말하지 마세요." : ""));
		result.putObject(CLIENT_EVENT).put("name", EVENT).set("data", suggestion);
		return result;
	}

	private JsonNode rejected(String reason) {
		return objectMapper.createObjectNode().put("accepted", false).put("reason", reason);
	}

	private static boolean position(JsonNode value) {
		return value != null && value.isNumber() && Double.isFinite(value.doubleValue())
			&& Math.abs(value.doubleValue()) <= POSITION_MAX;
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node == null ? null : node.get(field);
		return value != null && value.isString() ? value.stringValue() : null;
	}

	private static Iterable<JsonNode> array(JsonNode node) {
		return node != null && node.isArray() ? node : java.util.List.of();
	}

	/** strict 모드는 모든 속성이 required여야 하고 길이 제한 키워드를 보장하지 않아, 길이는 서버에서 검사한다. */
	private static JsonNode schema(ObjectMapper mapper) {
		ObjectNode move = mapper.createObjectNode().put("type", "object").put("additionalProperties", false);
		ObjectNode moveProperties = move.putObject("properties");
		moveProperties.putObject("furnitureId").put("type", "string");
		moveProperties.putObject("x").put("type", "number");
		moveProperties.putObject("z").put("type", "number");
		ObjectNode rotation = moveProperties.putObject("rotation").put("type", "integer");
		rotation.putArray("enum").add(0).add(90).add(180).add(270);
		moveProperties.putObject("reason").put("type", "string").put("description", REASON_MAX + "자 이하");
		move.putArray("required").add("furnitureId").add("x").add("z").add("rotation").add("reason");

		ObjectNode root = mapper.createObjectNode().put("type", "object").put("additionalProperties", false);
		ObjectNode properties = root.putObject("properties");
		properties.putObject("pageId").put("type", "string");
		properties.putObject("summary").put("type", "string").put("description", SUMMARY_MAX + "자 이하 한 문장");
		ObjectNode topic = properties.putObject("topic").put("type", "string").put("description", "추천의 주된 근거");
		TOPICS.forEach(topic.putArray("enum")::add);
		properties.putObject("mibtApplied").put("type", "boolean")
			.put("description", "get_my_mibt 결과의 색·소재·분위기를 이유에 반영했으면 true");
		ObjectNode moves = properties.putObject("moves").put("type", "array");
		moves.set("items", move);

		ObjectNode add = mapper.createObjectNode().put("type", "object").put("additionalProperties", false);
		ObjectNode addProperties = add.putObject("properties");
		ObjectNode kind = addProperties.putObject("kind").put("type", "string");
		KINDS.forEach(kind.putArray("enum")::add);
		addProperties.putObject("name").put("type", "string").put("description", NAME_MAX + "자 이하, 예: 퀸 침대");
		for (String field : new String[] {"width", "depth", "height"}) {
			addProperties.putObject(field).put("type", "number").put("description", "mm, 회전 0 기준");
		}
		addProperties.putObject("x").put("type", "number").put("description", "가구 중심 mm");
		addProperties.putObject("z").put("type", "number").put("description", "가구 중심 mm");
		ObjectNode addRotation = addProperties.putObject("rotation").put("type", "integer");
		addRotation.putArray("enum").add(0).add(90).add(180).add(270);
		addProperties.putObject("reason").put("type", "string").put("description", REASON_MAX + "자 이하");
		add.putArray("required").add("kind").add("name").add("width").add("depth").add("height").add("x").add("z")
			.add("rotation").add("reason");
		ObjectNode addsSchema = properties.putObject("adds").put("type", "array")
			.put("description", "새로 놓을 가구. 기존 가구만 옮길 때는 빈 배열");
		addsSchema.set("items", add);
		root.putArray("required").add("pageId").add("summary").add("topic").add("mibtApplied").add("moves").add("adds");
		return root;
	}

	/** 90, 90.0, 9e1처럼 표기가 달라도 값이 정확히 허용 회전이면 정수로 돌려준다. 90.5처럼 소수부가 있으면 거절한다. */
	private static Integer rotation(JsonNode node) {
		if (node == null || !node.isNumber()) return null;
		double value = node.doubleValue();
		if (value != Math.rint(value) || !ROTATIONS.contains((int) value)) return null;
		return (int) value;
	}
}
