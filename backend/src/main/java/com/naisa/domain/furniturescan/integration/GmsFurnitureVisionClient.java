package com.naisa.domain.furniturescan.integration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.furniturescan.domain.FurnitureSpec;
import com.naisa.domain.furniturescan.domain.FurnitureSpec.InvalidSpecException;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * OpenAI 호환 Responses API로 가구 사진을 읽는다. 챗봇과 같은 공급자·키를 쓰지만 스트리밍하지 않고 한 번에 받는다.
 *
 * <p>비용을 줄이려고 다음을 지킨다.
 * <ul>
 *   <li>이미지는 {@code detail: low}로 보낸다. 작은 해상도 한 장으로 보고 토큰이 고정된다. 가구 종류·비율·색에는 충분하다.</li>
 *   <li>출력은 strict JSON 스키마로 enum과 정수만 받는다. 설명 문장을 만들지 않아 출력 토큰이 작다.</li>
 *   <li>대화 기록을 남기지 않는다({@code store: false}).</li>
 * </ul>
 */
@Component
public class GmsFurnitureVisionClient implements FurnitureVisionClient {

	private final AiProperties ai;
	private final FurnitureScanProperties properties;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	@Autowired
	public GmsFurnitureVisionClient(AiProperties ai, FurnitureScanProperties properties, ObjectMapper objectMapper) {
		this(ai, properties, objectMapper, HttpClient.newBuilder()
			.connectTimeout(ai.getConnectTimeout())
			.followRedirects(HttpClient.Redirect.NEVER)
			.build());
	}

	GmsFurnitureVisionClient(AiProperties ai, FurnitureScanProperties properties, ObjectMapper objectMapper,
		HttpClient httpClient) {
		this.ai = ai;
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
	}

	@Override
	public Result describe(byte[] jpeg) {
		if (!ai.enabled()) throw new BusinessException(ErrorCode.AI_NOT_READY);
		HttpRequest request = HttpRequest.newBuilder(responsesUri())
			.timeout(ai.getResponseTimeout())
			.header("Content-Type", "application/json")
			.header("Authorization", "Bearer " + ai.getApiKey())
			.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body(jpeg))))
			.build();
		HttpResponse<String> response;
		try {
			response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (HttpTimeoutException exception) {
			throw new TransientVisionException("AI 응답 시간이 지났습니다.");
		} catch (IOException exception) {
			throw new TransientVisionException("AI에 연결하지 못했습니다.");
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new BusinessException(ErrorCode.AI_PROVIDER_ERROR, "사진 분석이 취소되었습니다.");
		}
		int status = response.statusCode();
		if (status == 429 || status >= 500) throw new TransientVisionException("AI 공급자 오류: " + status);
		if (status < 200 || status >= 300) throw new BusinessException(ErrorCode.AI_PROVIDER_ERROR);
		return read(response.body());
	}

	/** 요청 본문. 시험과 토큰 측정에서 같은 본문을 쓰도록 패키지 안에 연다. */
	ObjectNode body(byte[] jpeg) {
		ObjectNode body = objectMapper.createObjectNode();
		body.put("model", model());
		body.put("instructions", FurnitureScanPrompt.TEXT);
		ObjectNode image = body.putArray("input").addObject().put("role", "user")
			.putArray("content").addObject();
		image.put("type", "input_image");
		image.put("image_url", "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg));
		image.put("detail", "low");
		body.putObject("text").set("format", FurnitureSpec.schema(objectMapper));
		body.put("max_output_tokens", properties.getMaxOutputTokens());
		body.put("store", false);
		return body;
	}

	/** 응답에서 모델이 쓴 글(output_text)을 JSON으로 읽고 사용량을 꺼낸다. */
	Result read(String responseBody) {
		JsonNode response;
		try {
			response = objectMapper.readTree(responseBody);
		} catch (JacksonException exception) {
			throw new TransientVisionException("AI 응답을 읽지 못했습니다.");
		}
		StringBuilder text = new StringBuilder();
		for (JsonNode item : response.path("output")) {
			for (JsonNode content : item.path("content")) {
				if ("output_text".equals(content.path("type").asString(""))) text.append(content.path("text").asString(""));
			}
		}
		JsonNode usage = response.path("usage");
		int inputTokens = usage.path("input_tokens").asInt(0);
		int outputTokens = usage.path("output_tokens").asInt(0);
		JsonNode output;
		try {
			output = text.isEmpty() ? null : objectMapper.readTree(text.toString());
		} catch (JacksonException exception) {
			output = null;
		}
		// JSON이 아니어도 토큰은 썼다. output을 비워 돌려주고, 형식 판정은 FurnitureSpec.read가 한다.
		return new Result(output, inputTokens, outputTokens);
	}

	/** 사진 분석 전용 모델이 있으면 그것을, 없으면 챗봇 모델을 쓴다. */
	public String model() {
		return properties.getModel().isEmpty() ? ai.getModel() : properties.getModel();
	}

	private URI responsesUri() {
		String base = ai.getBaseUrl().toString().replaceAll("/+$", "");
		return URI.create(base + "/responses");
	}
}
