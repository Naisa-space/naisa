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

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void sendsTheScreenPartOfAToolResultAsAnEventAndNotToTheModel() throws Exception {
		AiProperties properties = new AiProperties();
		properties.setApiKey("secret");
		HttpClient http = mock(HttpClient.class);
		HttpResponse<Stream<String>> call = mock(HttpResponse.class);
		when(call.statusCode()).thenReturn(200);
		when(call.body()).thenReturn(Stream.of(
			"data: {\"type\":\"response.output_item.done\",\"item\":{\"type\":\"function_call\",\"call_id\":\"c1\",\"name\":\"propose_layout\",\"arguments\":\"{}\"}}",
			"data: {\"type\":\"response.completed\",\"response\":{\"id\":\"r1\",\"usage\":{}}}"));
		HttpResponse<Stream<String>> text = mock(HttpResponse.class);
		when(text.statusCode()).thenReturn(200);
		when(text.body()).thenReturn(Stream.of(
			"data: {\"type\":\"response.output_text.delta\",\"delta\":\"미리보기를 보냈어요\"}",
			"data: {\"type\":\"response.completed\",\"response\":{\"id\":\"r2\",\"usage\":{}}}"));
		java.util.List<String> bodies = new java.util.concurrent.CopyOnWriteArrayList<>();
		doReturn(call).doReturn(text).when(http).send(org.mockito.ArgumentMatchers.argThat(request -> {
			bodies.add(body(request));
			return true;
		}), any(HttpResponse.BodyHandler.class));
		ObjectMapper mapper = new ObjectMapper();
		ChatToolRegistry tools = mock(ChatToolRegistry.class);
		when(tools.definitions()).thenReturn(mapper.createArrayNode());
		when(tools.execute(any(), any(), any())).thenAnswer(ignored -> {
			tools.jackson.databind.node.ObjectNode output = mapper.createObjectNode().put("accepted", true);
			output.putObject(ChatTool.CLIENT_EVENT).put("name", "suggestion").putObject("data").put("pageId", "page-1");
			return output;
		});
		ChatToolAccessService access = mock(ChatToolAccessService.class);
		when(access.authorizedContext(1L, 2L)).thenReturn(new ChatTool.Context(1L, 2L));
		GmsResponsesClient client = new GmsResponsesClient(properties, tools, access,
			mock(InteriorSystemPrompt.class), mapper, http);
		java.util.List<AiModelClient.Event> events = new java.util.ArrayList<>();

		AiModelClient.Answer answer = client.generate(new AiModelClient.Request(1L, 2L, List.of()), ignored -> { },
			events::add);

		org.assertj.core.api.Assertions.assertThat(answer.content()).isEqualTo("미리보기를 보냈어요");
		org.assertj.core.api.Assertions.assertThat(events).singleElement().satisfies(event -> {
			org.assertj.core.api.Assertions.assertThat(event.name()).isEqualTo("suggestion");
			org.assertj.core.api.Assertions.assertThat(event.data().get("pageId").stringValue()).isEqualTo("page-1");
		});
		// 두 번째 요청(Tool 결과를 모델에 돌려주는 요청)에는 화면용 부분이 없다.
		org.assertj.core.api.Assertions.assertThat(bodies.getLast()).contains("accepted").doesNotContain("clientEvent")
			.doesNotContain("page-1");
	}

	/** 요청 본문을 문자열로 읽는다. */
	private static String body(java.net.http.HttpRequest request) {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
		request.bodyPublisher().orElseThrow().subscribe(new java.util.concurrent.Flow.Subscriber<java.nio.ByteBuffer>() {
			@Override public void onSubscribe(java.util.concurrent.Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
			@Override public void onNext(java.nio.ByteBuffer item) {
				byte[] bytes = new byte[item.remaining()];
				item.get(bytes);
				out.writeBytes(bytes);
			}
			@Override public void onError(Throwable throwable) { done.countDown(); }
			@Override public void onComplete() { done.countDown(); }
		});
		try { done.await(); }
		catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
		return out.toString(java.nio.charset.StandardCharsets.UTF_8);
	}
}
