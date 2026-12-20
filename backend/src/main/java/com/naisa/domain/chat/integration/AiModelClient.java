package com.naisa.domain.chat.integration;

import java.util.List;
import java.util.function.Consumer;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.chat.domain.ChatMessage;

public interface AiModelClient {
	Answer generate(Request request, Consumer<String> onDelta);

	/** Tool이 화면에 보낼 것(배치 추천 등)이 있으면 onEvent로 받는다. 지원하지 않는 구현은 버린다. */
	default Answer generate(Request request, Consumer<String> onDelta, Consumer<Event> onEvent) {
		return generate(request, onDelta);
	}

	record Event(String name, JsonNode data) { }

	record Request(Long projectId, Long userId, List<ChatMessage> history) { }
	record Answer(String content, int inputTokens, int outputTokens) { }
}
