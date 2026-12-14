package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.naisa.domain.chat.domain.ChatConversation;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

class ChatStreamServiceTest {

	@Test
	void rejectsAnUnavailableProviderBeforeSavingTheQuestion() {
		ChatConversationService conversations = mock(ChatConversationService.class);
		when(conversations.requireOwned(1L, 2L, 3L)).thenReturn(mock(ChatConversation.class));
		AiProperties properties = new AiProperties();
		properties.setApiKey(" ");
		AiRequestRateLimiter rateLimiter = mock(AiRequestRateLimiter.class);
		ChatStreamService service = new ChatStreamService(conversations, mock(AiModelClient.class),
			properties, rateLimiter);

		assertThatThrownBy(() -> service.start(1L, 2L, 3L, UUID.randomUUID(), "question"))
			.isInstanceOf(BusinessException.class)
			.extracting(error -> ((BusinessException) error).getErrorCode())
			.isEqualTo(ErrorCode.AI_NOT_READY);
		verifyNoInteractions(rateLimiter);
	}
}
