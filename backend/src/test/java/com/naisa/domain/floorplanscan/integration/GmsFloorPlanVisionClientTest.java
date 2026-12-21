package com.naisa.domain.floorplanscan.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.floorplanscan.integration.FloorPlanVisionClient.TransientVisionException;
import com.naisa.global.exception.BusinessException;

class GmsFloorPlanVisionClientTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	@Test
	void sendsOneImageAndAStrictSchemaWithoutKeepingTheConversation() {
		JsonNode body = client(mock(HttpClient.class), new FloorPlanScanProperties()).body(new byte[] {1, 2, 3}, "");

		JsonNode content = body.get("input").get(0).get("content");
		assertThat(content).hasSize(1);
		assertThat(content.get(0).get("type").asString()).isEqualTo("input_image");
		assertThat(content.get(0).get("detail").asString()).isEqualTo("high");
		assertThat(content.get(0).get("image_url").asString()).isEqualTo("data:image/jpeg;base64,AQID");
		assertThat(body.at("/text/format/strict").booleanValue()).isTrue();
		assertThat(body.get("store").booleanValue()).isFalse();
		assertThat(body.get("instructions").asString()).isEqualTo(FloorPlanScanPrompt.TEXT);
		assertThat(body.get("max_output_tokens").asInt()).isEqualTo(4000);
	}

	@Test
	void addsTheUserNoteAfterTheImageAndCanSendALowDetailImage() {
		FloorPlanScanProperties properties = new FloorPlanScanProperties();
		properties.setImageDetail("low");
		JsonNode body = client(mock(HttpClient.class), properties).body(new byte[1], "욕실이 두 개예요");

		JsonNode content = body.get("input").get(0).get("content");
		assertThat(content.get(0).get("detail").asString()).isEqualTo("low");
		assertThat(content.get(1).get("type").asString()).isEqualTo("input_text");
		assertThat(content.get(1).get("text").asString()).endsWith("욕실이 두 개예요");
		// 지시문은 그대로라 공급자의 앞부분 캐시가 깨지지 않는다.
		assertThat(body.get("instructions").asString()).isEqualTo(FloorPlanScanPrompt.TEXT);
	}

	@Test
	void readsTheAnswerAndUsageEvenWhenTheAnswerIsCutOff() {
		FloorPlanVisionClient.Result result = client(mock(HttpClient.class), new FloorPlanScanProperties()).read("""
			{"output":[{"type":"message","content":[{"type":"output_text","text":"{\\"plan\\":true,\\"rooms\\":["}]}],
			 "usage":{"input_tokens":1400,"output_tokens":4000}}
			""");
		assertThat(result.output()).isNull();
		assertThat(result.inputTokens()).isEqualTo(1400);
		assertThat(result.outputTokens()).isEqualTo(4000);
	}

	@Test
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void separatesErrorsWorthRetryingFromOthers() throws Exception {
		FloorPlanScanProperties properties = new FloorPlanScanProperties();
		assertThatThrownBy(() -> client(respond(429), properties).describe(new byte[1], ""))
			.isInstanceOf(TransientVisionException.class);
		assertThatThrownBy(() -> client(respond(400), properties).describe(new byte[1], ""))
			.isInstanceOf(BusinessException.class);
		AiProperties noKey = new AiProperties();
		assertThatThrownBy(() -> new GmsFloorPlanVisionClient(noKey, properties, MAPPER, mock(HttpClient.class))
			.describe(new byte[1], "")).isInstanceOf(BusinessException.class);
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

	private static GmsFloorPlanVisionClient client(HttpClient http, FloorPlanScanProperties properties) {
		AiProperties ai = new AiProperties();
		ai.setApiKey("secret");
		return new GmsFloorPlanVisionClient(ai, properties, MAPPER, http);
	}
}
