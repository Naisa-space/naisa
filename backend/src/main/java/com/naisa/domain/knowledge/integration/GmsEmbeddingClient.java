package com.naisa.domain.knowledge.integration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.chat.integration.AiProperties;

/** GMS(OpenAI 호환) /embeddings. 키·주소는 챗봇과 같은 naisa.ai 설정을 쓴다. */
@Component
public class GmsEmbeddingClient implements EmbeddingClient {
	private final AiProperties ai;
	private final KnowledgeProperties properties;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	@Autowired
	public GmsEmbeddingClient(AiProperties ai, KnowledgeProperties properties, ObjectMapper objectMapper) {
		this(ai, properties, objectMapper, HttpClient.newBuilder()
			.connectTimeout(ai.getConnectTimeout())
			.followRedirects(HttpClient.Redirect.NEVER)
			.build());
	}

	GmsEmbeddingClient(AiProperties ai, KnowledgeProperties properties, ObjectMapper objectMapper, HttpClient httpClient) {
		this.ai = ai;
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
	}

	@Override
	public String model() {
		return properties.getEmbeddingModel();
	}

	@Override
	public List<float[]> embed(List<String> inputs) {
		if (inputs.isEmpty()) return List.of();
		if (!ai.enabled()) throw new EmbeddingUnavailableException("AI API 키가 없습니다.");
		ObjectNode body = objectMapper.createObjectNode();
		body.put("model", model());
		inputs.forEach(body.putArray("input")::add);
		HttpRequest request = HttpRequest.newBuilder(uri())
			.timeout(properties.getEmbeddingTimeout())
			.header("Content-Type", "application/json")
			.header("Authorization", "Bearer " + ai.getApiKey())
			.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
			.build();
		HttpResponse<String> response;
		try {
			response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		}
		catch (IOException exception) {
			throw new EmbeddingUnavailableException("임베딩 API에 연결하지 못했습니다.");
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new EmbeddingUnavailableException("임베딩 요청이 취소되었습니다.");
		}
		if (response.statusCode() < 200 || response.statusCode() >= 300) {
			throw new EmbeddingUnavailableException("임베딩 API 오류: " + response.statusCode());
		}
		return parse(response.body(), inputs.size());
	}

	private List<float[]> parse(String json, int expected) {
		JsonNode data;
		try {
			data = objectMapper.readTree(json).get("data");
		}
		catch (RuntimeException exception) {
			throw new EmbeddingUnavailableException("임베딩 응답을 읽지 못했습니다.");
		}
		if (data == null || !data.isArray() || data.size() != expected) {
			throw new EmbeddingUnavailableException("임베딩 응답 개수가 다릅니다.");
		}
		float[][] vectors = new float[expected][];
		for (JsonNode item : data) {
			int index = item.path("index").asInt(-1);
			JsonNode embedding = item.get("embedding");
			if (index < 0 || index >= expected || embedding == null || !embedding.isArray() || embedding.isEmpty()) {
				throw new EmbeddingUnavailableException("임베딩 응답 형식이 다릅니다.");
			}
			float[] vector = new float[embedding.size()];
			for (int i = 0; i < vector.length; i++) vector[i] = embedding.get(i).floatValue();
			vectors[index] = vector;
		}
		List<float[]> result = new ArrayList<>(expected);
		for (float[] vector : vectors) {
			if (vector == null) throw new EmbeddingUnavailableException("임베딩 응답에 빠진 항목이 있습니다.");
			result.add(vector);
		}
		return result;
	}

	private URI uri() {
		return URI.create(ai.getBaseUrl().toString().replaceAll("/+$", "") + "/embeddings");
	}
}
