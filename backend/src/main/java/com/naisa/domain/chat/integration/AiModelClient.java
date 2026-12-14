package com.naisa.domain.chat.integration;

import java.util.List;
import java.util.function.Consumer;

import com.naisa.domain.chat.domain.ChatMessage;

public interface AiModelClient {
	Answer generate(Request request, Consumer<String> onDelta);

	record Request(Long projectId, Long userId, List<ChatMessage> history) { }
	record Answer(String content, int inputTokens, int outputTokens) { }
}
