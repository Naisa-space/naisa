package com.naisa.domain.furniturescan.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.furniturescan.domain.FurnitureSpec;
import com.naisa.domain.furniturescan.domain.FurnitureSpec.InvalidSpecException;
import com.naisa.domain.furniturescan.integration.FurnitureVisionClient.TransientVisionException;
import com.naisa.global.exception.BusinessException;

class GmsFurnitureVisionClientTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	@Test
	void sendsASmallImageAndAStrictSchemaWithoutKeepingTheConversation() {
		JsonNode body = client(mock(HttpClient.class)).body(new byte[] {1, 2, 3});

		JsonNode image = body.get("input").get(0).get("content").get(0);
		assertThat(image.get("type").asString()).isEqualTo("input_image");
		assertThat(image.get("detail").asString()).isEqualTo("low");
		assertThat(image.get("image_url").asString()).isEqualTo("data:image/jpeg;base64,AQID");
		assertThat(body.get("text").get("format").get("strict").booleanValue()).isTrue();
		assertThat(body.get("store").booleanValue()).isFalse();
		assertThat(body.get("instructions").asString()).isEqualTo(FurnitureScanPrompt.TEXT);
		assertThat(body.has("stream")).isFalse();
	}

	@Test
	void readsTheAnswerTextAndTokenUsage() {
		FurnitureVisionClient.Result result = client(mock(HttpClient.class)).read("""
			{"output":[{"type":"reasoning","summary":[]},
			  {"type":"message","content":[{"type":"output_text","text":"{\\"kind\\":\\"bed\\"}"}]}],
			 "usage":{"input_tokens":512,"output_tokens":33}}
			""");

		assertThat(result.output().get("kind").asString()).isEqualTo("bed");
		assertThat(result.inputTokens()).isEqualTo(512);
		assertThat(result.outputTokens()).isEqualTo(33);
		FurnitureVisionClient.Result prose = client(mock(HttpClient.class)).read("""
			{"output":[{"type":"message","content":[{"type":"output_text","text":"소파 같아요"}]}],
			 "usage":{"input_tokens":90,"output_tokens":20}}
			""");
		assertThat(prose.output()).isNull();
		assertThat(prose.inputTokens()).isEqualTo(90);
		assertThat(prose.outputTokens()).isEqualTo(20);
		assertThatThrownBy(() -> FurnitureSpec.read(prose.output())).isInstanceOf(InvalidSpecException.class);
	}

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void separatesErrorsWorthRetryingFromOthers() throws Exception {
		assertThatThrownBy(() -> client(respond(429)).describe(new byte[1])).isInstanceOf(TransientVisionException.class);
		assertThatThrownBy(() -> client(respond(503)).describe(new byte[1])).isInstanceOf(TransientVisionException.class);
		assertThatThrownBy(() -> client(respond(400)).describe(new byte[1])).isInstanceOf(BusinessException.class);

		HttpClient slow = mock(HttpClient.class);
		doThrow(new HttpTimeoutException("slow")).when(slow).send(any(), any(HttpResponse.BodyHandler.class));
		assertThatThrownBy(() -> client(slow).describe(new byte[1])).isInstanceOf(TransientVisionException.class);
	}

	@Test
	void usesTheScanModelWhenSetAndTheChatModelOtherwise() {
		AiProperties ai = new AiProperties();
		ai.setApiKey("test-key");
		ai.setModel("chat-model");
		FurnitureScanProperties scan = new FurnitureScanProperties();
		GmsFurnitureVisionClient client = new GmsFurnitureVisionClient(ai, scan, MAPPER, mock(HttpClient.class));
		assertThat(client.body(new byte[1]).get("model").asString()).isEqualTo("chat-model");

		scan.setModel(" gpt-4o ");
		assertThat(client.body(new byte[1]).get("model").asString()).isEqualTo("gpt-4o");
	}

	@Test
	void refusesToCallWithoutAKey() {
		AiProperties ai = new AiProperties();
		GmsFurnitureVisionClient client = new GmsFurnitureVisionClient(ai, new FurnitureScanProperties(), MAPPER,
			mock(HttpClient.class));
		assertThatThrownBy(() -> client.describe(new byte[1])).isInstanceOf(BusinessException.class);
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static HttpClient respond(int status) throws Exception {
		HttpClient http = mock(HttpClient.class);
		HttpResponse<String> response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(status);
		when(response.body()).thenReturn("{}");
		doReturn(response).when(http).send(any(), any(HttpResponse.BodyHandler.class));
		return http;
	}

	private static GmsFurnitureVisionClient client(HttpClient http) {
		AiProperties ai = new AiProperties();
		ai.setApiKey("secret");
		return new GmsFurnitureVisionClient(ai, new FurnitureScanProperties(), MAPPER, http);
	}
}
