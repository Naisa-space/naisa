package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import com.naisa.domain.knowledge.domain.KnowledgeChunk;
import com.naisa.domain.knowledge.service.KnowledgeSearchService;
import com.naisa.domain.knowledge.service.KnowledgeSearchService.Hit;
import com.naisa.domain.knowledge.service.KnowledgeSearchService.Mode;
import com.naisa.domain.knowledge.service.KnowledgeSearchService.Result;

class SearchKnowledgeToolTest {
	private static final ObjectMapper MAPPER = JsonMapper.shared();
	private static final ChatTool.Context CONTEXT = new ChatTool.Context(1L, 2L);
	private final KnowledgeSearchService search = mock(KnowledgeSearchService.class);
	private final SearchKnowledgeTool tool = new SearchKnowledgeTool(search, MAPPER);

	private static KnowledgeChunk chunk(String docId, String section) {
		return new KnowledgeChunk(docId, "비보", "fengshui", section, "본문 " + section, List.of("비보"),
			List.of("https://encykorea.aks.ac.kr/Article/E0060401"));
	}

	@Test
	void givesTheModelTheTextsAndTheScreenOnlyTheSources() {
		when(search.search("현관 비보")).thenReturn(new Result(Mode.EMBEDDING,
			List.of(new Hit(chunk("05_bibo", "비보란"), 0.61), new Hit(chunk("05_bibo", "집에서의 비보"), 0.52))));

		JsonNode result = tool.execute(CONTEXT, MAPPER.readTree("{\"query\":\"현관 비보\"}"));

		assertThat(result.get("found").booleanValue()).isTrue();
		assertThat(result.get("results")).hasSize(2);
		assertThat(result.get("results").get(0).get("text").stringValue()).isEqualTo("본문 비보란");
		JsonNode event = result.get(ChatTool.CLIENT_EVENT);
		assertThat(event.get("name").stringValue()).isEqualTo("sources");
		JsonNode first = event.get("data").get("items").get(0);
		assertThat(first.get("docId").stringValue()).isEqualTo("05_bibo");
		assertThat(first.get("url").stringValue()).startsWith("https://encykorea");
		assertThat(first.has("text")).as("화면에는 본문을 보내지 않는다").isFalse();
	}

	@Test
	void tellsTheModelNotToMakeThingsUpWhenNothingMatches() {
		when(search.search(anyString())).thenReturn(new Result(Mode.KEYWORD, List.of()));

		JsonNode result = tool.execute(CONTEXT, MAPPER.readTree("{\"query\":\"구성 비성 판단\"}"));

		assertThat(result.get("found").booleanValue()).isFalse();
		assertThat(result.get("message").stringValue()).contains("지어내지");
		assertThat(result.has(ChatTool.CLIENT_EVENT)).isFalse();
	}

	@Test
	void keepsTheChatGoingWhenSearchBreaks() {
		when(search.search(anyString())).thenThrow(new IllegalStateException("DB 장애"));

		JsonNode result = tool.execute(CONTEXT, MAPPER.readTree("{\"query\":\"남향\"}"));

		assertThat(result.get("found").booleanValue()).isFalse();
		assertThat(result.get("message").stringValue()).contains("일반적인 내용");
	}

	@Test
	void rejectsEmptyOrLongQueriesWithoutSearching() {
		assertThat(tool.execute(CONTEXT, MAPPER.readTree("{\"query\":\"  \"}")).get("rejected").booleanValue()).isTrue();
		assertThat(tool.execute(CONTEXT, MAPPER.readTree("{\"query\":\"" + "가".repeat(201) + "\"}"))
			.get("rejected").booleanValue()).isTrue();
		verify(search, never()).search(anyString());
	}
}
