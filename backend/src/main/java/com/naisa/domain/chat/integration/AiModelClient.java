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
	/**
	 * @param roundInputTokens Tool을 부를 때마다 모델에 다시 보낸 요청 하나하나의 입력 토큰. 한도 확인과 측정에 쓴다.
	 */
	record Answer(String content, int inputTokens, int outputTokens, List<Integer> roundInputTokens) {
		public Answer(String content, int inputTokens, int outputTokens) {
			this(content, inputTokens, outputTokens, List.of());
		}

		public Answer {
			roundInputTokens = List.copyOf(roundInputTokens);
		}

		/** 요청 하나의 가장 큰 입력 토큰 */
		public int maxRoundInputTokens() {
			return roundInputTokens.stream().mapToInt(Integer::intValue).max().orElse(inputTokens);
		}
	}
}
