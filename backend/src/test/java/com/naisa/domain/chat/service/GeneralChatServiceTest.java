package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

class GeneralChatServiceTest {

	@Test
	void rejectsAnUnavailableProviderBeforeCountingTheRequest() {
		AiProperties properties = new AiProperties();
		properties.setApiKey(" ");
		AiRequestRateLimiter rateLimiter = mock(AiRequestRateLimiter.class);
		GeneralChatService service = new GeneralChatService(mock(AiModelClient.class), properties, rateLimiter);

		assertThatThrownBy(() -> service.start(3L, "현관 거울 위치", List.of()))
			.isInstanceOf(BusinessException.class)
			.extracting(error -> ((BusinessException) error).getErrorCode())
			.isEqualTo(ErrorCode.AI_NOT_READY);
		verifyNoInteractions(rateLimiter);
	}

	@Test
	void rejectsBlankQuestions() {
		GeneralChatService service = new GeneralChatService(mock(AiModelClient.class), ready(),
			mock(AiRequestRateLimiter.class));

		assertThatThrownBy(() -> service.start(3L, "  ", List.of()))
			.isInstanceOf(BusinessException.class)
			.extracting(error -> ((BusinessException) error).getErrorCode())
			.isEqualTo(ErrorCode.AI_INVALID_REQUEST);
	}

	@Test
	void asksWithoutAProjectAndKeepsOnlyTheRecentHistory() {
		AiModelClient model = mock(AiModelClient.class);
		when(model.generate(any(), any(), any())).thenReturn(new AiModelClient.Answer("답", 10, 5, List.of(10)));
		AiRequestRateLimiter rateLimiter = mock(AiRequestRateLimiter.class);
		GeneralChatService service = new GeneralChatService(model, ready(), rateLimiter);
		List<GeneralChatService.Turn> history = new ArrayList<>();
		for (int index = 0; index < 14; index++) {
			history.add(new GeneralChatService.Turn(index % 2 == 0 ? ChatRole.USER : ChatRole.ASSISTANT, "대화 " + index));
		}
		history.add(new GeneralChatService.Turn(ChatRole.ASSISTANT, " "));

		service.start(3L, " 소파와 TV 거리는? ", history);

		ArgumentCaptor<AiModelClient.Request> request = ArgumentCaptor.forClass(AiModelClient.Request.class);
		verify(model, timeout(2_000)).generate(request.capture(), any(), any());
		verify(rateLimiter).acquire(3L);
		assertThat(request.getValue().general()).isTrue();
		assertThat(request.getValue().userId()).isEqualTo(3L);
		List<ChatMessage> messages = request.getValue().history();
		assertThat(messages).hasSize(GeneralChatService.MAX_HISTORY);
		assertThat(messages.getLast().getContent()).isEqualTo("소파와 TV 거리는?");
		assertThat(messages.getLast().getRole()).isEqualTo(ChatRole.USER);
		assertThat(messages.getFirst().getContent()).isEqualTo("대화 5");
	}

	private static AiProperties ready() {
		AiProperties properties = new AiProperties();
		properties.setApiKey("test-key");
		return properties;
	}
}
