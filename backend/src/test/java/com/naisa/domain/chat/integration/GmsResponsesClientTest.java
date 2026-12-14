package com.naisa.domain.chat.integration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.service.ChatTool;
import com.naisa.domain.chat.service.ChatToolAccessService;
import com.naisa.domain.chat.service.ChatToolRegistry;
import com.naisa.domain.chat.service.InteriorSystemPrompt;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

class GmsResponsesClientTest {

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void closesTheResponseStreamForProviderErrors() throws Exception {
		AiProperties properties = new AiProperties();
		properties.setApiKey("secret");
		HttpClient http = mock(HttpClient.class);
		HttpResponse<Stream<String>> response = mock(HttpResponse.class);
		AtomicBoolean closed = new AtomicBoolean();
		when(response.statusCode()).thenReturn(429);
		when(response.body()).thenReturn(Stream.<String>empty().onClose(() -> closed.set(true)));
		doReturn(response).when(http).send(any(), any(HttpResponse.BodyHandler.class));
		ChatToolRegistry tools = mock(ChatToolRegistry.class);
		when(tools.definitions()).thenReturn(new ObjectMapper().createArrayNode());
		ChatToolAccessService access = mock(ChatToolAccessService.class);
		when(access.authorizedContext(1L, 2L)).thenReturn(new ChatTool.Context(1L, 2L));
		GmsResponsesClient client = new GmsResponsesClient(properties, tools, access,
			mock(InteriorSystemPrompt.class), new ObjectMapper(), http);

		assertThatThrownBy(() -> client.generate(new AiModelClient.Request(1L, 2L, List.of()), ignored -> { }))
			.isInstanceOf(BusinessException.class);
		org.assertj.core.api.Assertions.assertThat(closed).isTrue();
	}

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void mapsThePerRequestHttpTimeout() throws Exception {
		AiProperties properties = new AiProperties();
		properties.setApiKey("secret");
		HttpClient http = mock(HttpClient.class);
		org.mockito.Mockito.doThrow(new HttpTimeoutException("timeout"))
			.when(http).send(any(), any(HttpResponse.BodyHandler.class));
		ChatToolRegistry tools = mock(ChatToolRegistry.class);
		when(tools.definitions()).thenReturn(new ObjectMapper().createArrayNode());
		ChatToolAccessService access = mock(ChatToolAccessService.class);
		when(access.authorizedContext(1L, 2L)).thenReturn(new ChatTool.Context(1L, 2L));
		GmsResponsesClient client = new GmsResponsesClient(properties, tools, access,
			mock(InteriorSystemPrompt.class), new ObjectMapper(), http);

		assertThatThrownBy(() -> client.generate(new AiModelClient.Request(1L, 2L, List.of()), ignored -> { }))
			.isInstanceOf(BusinessException.class)
			.extracting(error -> ((BusinessException) error).getErrorCode())
			.isEqualTo(ErrorCode.AI_TIMEOUT);
	}

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void enforcesTheWholeAgentDeadlineAcrossToolCalls() throws Exception {
		AiProperties properties = new AiProperties();
		properties.setApiKey("secret");
		properties.setAgentTimeout(Duration.ofMillis(20));
		HttpClient http = mock(HttpClient.class);
		HttpResponse<Stream<String>> response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(200);
		when(response.body()).thenReturn(Stream.of(
			"data: {\"type\":\"response.output_item.done\",\"item\":{\"type\":\"function_call\",\"call_id\":\"c1\",\"name\":\"slow\",\"arguments\":\"{}\"}}",
			"data: {\"type\":\"response.completed\",\"response\":{\"id\":\"r1\",\"usage\":{}}}"));
		doReturn(response).when(http).send(any(), any(HttpResponse.BodyHandler.class));
		ChatToolRegistry tools = mock(ChatToolRegistry.class);
		when(tools.definitions()).thenReturn(new ObjectMapper().createArrayNode());
		when(tools.execute(any(), any(), any())).thenAnswer(ignored -> {
			Thread.sleep(30);
			return new ObjectMapper().createObjectNode();
		});
		ChatToolAccessService access = mock(ChatToolAccessService.class);
		when(access.authorizedContext(1L, 2L)).thenReturn(new ChatTool.Context(1L, 2L));
		GmsResponsesClient client = new GmsResponsesClient(properties, tools, access,
			mock(InteriorSystemPrompt.class), new ObjectMapper(), http);

		assertThatThrownBy(() -> client.generate(new AiModelClient.Request(1L, 2L, List.of()), ignored -> { }))
			.isInstanceOf(BusinessException.class)
			.extracting(error -> ((BusinessException) error).getErrorCode())
			.isEqualTo(ErrorCode.AI_TIMEOUT);
	}
}
