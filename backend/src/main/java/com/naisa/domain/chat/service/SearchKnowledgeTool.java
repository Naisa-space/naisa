package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.knowledge.domain.KnowledgeChunk;
import com.naisa.domain.knowledge.service.KnowledgeSearchService;

/**
 * 풍수·사주·실내 공기·식물 지식 문서에서 질문과 가까운 조각을 찾는다.
 * 모델에는 본문을, 화면에는 근거 문서 목록(clientEvent "sources")만 보낸다.
 * 검색이 실패해도 예외를 던지지 않고 빈 결과를 돌려줘 챗봇이 일반 지식으로 답을 이어가게 한다.
 */
@Component
public class SearchKnowledgeTool implements ChatTool {
	public static final String NAME = "search_knowledge";
	public static final String EVENT = "sources";
	static final int QUERY_MAX = 200;

	private final KnowledgeSearchService searchService;
	private final ObjectMapper objectMapper;
	private final JsonNode parameters;

	public SearchKnowledgeTool(KnowledgeSearchService searchService, ObjectMapper objectMapper) {
		this.searchService = searchService;
		this.objectMapper = objectMapper;
		ObjectNode schema = objectMapper.createObjectNode();
		schema.put("type", "object");
		ObjectNode query = schema.putObject("properties").putObject("query");
		query.put("type", "string");
		query.put("description", "찾을 내용. 사용자 질문을 핵심어 위주로 다시 쓴 한국어 문장");
		schema.putArray("required").add("query");
		schema.put("additionalProperties", false);
		this.parameters = schema;
	}

	@Override public String name() { return NAME; }
	@Override public String description() {
		return "풍수(양택·배치 길흉·비보·오행), 사주 기초, 실내 식물·공기 문서에서 관련 내용을 최대 4개 찾습니다. 풍수·방위·기운을 묻거나 근거가 필요할 때 먼저 부르세요.";
	}
	@Override public JsonNode parameters() { return parameters; }

	@Override
	public JsonNode execute(Context context) {
		throw new IllegalStateException(NAME + "는 인자와 함께 불러야 합니다.");
	}

	@Override
	public JsonNode execute(Context context, JsonNode arguments) {
		JsonNode queryNode = arguments.get("query");
		String query = queryNode != null && queryNode.isString() ? queryNode.stringValue().strip() : "";
		ObjectNode output = objectMapper.createObjectNode();
		if (query.isEmpty() || query.length() > QUERY_MAX) {
			output.put("rejected", true);
			output.put("message", "query는 1~" + QUERY_MAX + "자로 써 주세요.");
			return output;
		}
		KnowledgeSearchService.Result result;
		try {
			result = searchService.search(query);
		}
		catch (RuntimeException exception) {
			output.put("found", false);
			output.put("message", "지식 문서를 검색하지 못했습니다. 문서 근거 없이 일반적인 내용이라고 밝히고 답하세요.");
			return output;
		}
		ArrayNode results = output.putArray("results");
		ArrayNode sources = objectMapper.createArrayNode();
		for (KnowledgeSearchService.Hit hit : result.hits()) {
			KnowledgeChunk chunk = hit.chunk();
			ObjectNode item = results.addObject();
			item.put("source", chunk.docId());
			item.put("title", chunk.title());
			item.put("section", chunk.section());
			item.put("text", chunk.body());
			ObjectNode source = sources.addObject();
			source.put("docId", chunk.docId());
			source.put("title", chunk.title());
			source.put("section", chunk.section());
			if (!chunk.sources().isEmpty()) source.put("url", chunk.sources().getFirst());
		}
		output.put("found", !result.hits().isEmpty());
		if (result.hits().isEmpty()) {
			output.put("message", "관련 문서가 없습니다. 문서에 없는 내용은 지어내지 말고 모른다고 하거나 일반적인 내용이라고 밝히세요.");
		}
		else {
			ObjectNode event = output.putObject(CLIENT_EVENT);
			event.put("name", EVENT);
			event.putObject("data").set("items", sources);
		}
		return output;
	}
}
