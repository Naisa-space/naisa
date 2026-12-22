package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import com.naisa.global.exception.BusinessException;

class ChatToolRegistryTest {

	private static final ObjectMapper MAPPER = JsonMapper.shared();
	private static final ChatTool.Context CONTEXT = new ChatTool.Context(1L, 2L);

	/** 인자를 받지 않는 기존 Tool */
	private static final ChatTool READ = new ChatTool() {
		@Override public String name() { return "read"; }
		@Override public String description() { return "읽기"; }
		@Override public JsonNode execute(Context context) { return MAPPER.createObjectNode().put("read", true); }
	};

	/** 인자 형식을 선언한 Tool */
	private static final ChatTool PROPOSE = new ChatTool() {
		@Override public String name() { return "propose"; }
		@Override public String description() { return "제안"; }
		@Override public JsonNode execute(Context context) { throw new AssertionError("인자와 함께 불려야 합니다"); }
		@Override public JsonNode parameters() {
			return MAPPER.readTree("{\"type\":\"object\",\"properties\":{\"note\":{\"type\":\"string\"}},"
				+ "\"required\":[\"note\"],\"additionalProperties\":false}");
		}
		@Override public JsonNode execute(Context context, JsonNode arguments) { return arguments; }
	};

	private final ChatToolRegistry registry = new ChatToolRegistry(List.of(READ, PROPOSE), MAPPER);

	@Test
	void toolsWithoutParametersStillRejectAnyArgument() {
		assertThat(registry.execute("read", "{}", CONTEXT).get("read").booleanValue()).isTrue();
		assertThatThrownBy(() -> registry.execute("read", "{\"projectId\":9}", CONTEXT))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("사용자 범위 인자");
	}

	@Test
	void toolsThatDeclareParametersReceiveThem() {
		assertThat(registry.execute("propose", "{\"note\":\"소파\"}", CONTEXT).get("note").stringValue())
			.isEqualTo("소파");
		assertThatThrownBy(() -> registry.execute("propose", "[1]", CONTEXT)).isInstanceOf(BusinessException.class);
	}

	@Test
	void definitionsUseTheDeclaredSchemaAndKeepTheEmptyOneForOthers() {
		JsonNode definitions = registry.definitions();

		assertThat(definitions.get(0).get("name").stringValue()).isEqualTo("propose");
		assertThat(definitions.get(0).get("parameters").get("required").get(0).stringValue()).isEqualTo("note");
		assertThat(definitions.get(1).get("parameters").get("properties")).isEmpty();
		assertThat(definitions.get(1).get("strict").booleanValue()).isTrue();
	}

	@Test
	void generalChatOnlyOffersAndRunsToolsThatNeedNoProject() {
		ChatTool search = new ChatTool() {
			@Override public String name() { return SearchKnowledgeTool.NAME; }
			@Override public String description() { return "검색"; }
			@Override public JsonNode execute(Context context) { return MAPPER.createObjectNode().put("searched", true); }
		};
		ChatToolRegistry withSearch = new ChatToolRegistry(List.of(READ, search), MAPPER);
		ChatTool.Context general = new ChatTool.Context(null, 2L);

		assertThat(withSearch.definitions(true)).extracting(node -> node.get("name").stringValue())
			.containsExactly(SearchKnowledgeTool.NAME);
		assertThat(withSearch.definitions(false)).hasSize(2);
		assertThat(withSearch.execute(SearchKnowledgeTool.NAME, "{}", general).get("searched").booleanValue()).isTrue();
		assertThatThrownBy(() -> withSearch.execute("read", "{}", general))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("등록되지 않은");
	}
}
