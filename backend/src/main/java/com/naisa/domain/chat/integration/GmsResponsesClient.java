package com.naisa.domain.chat.integration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.service.ChatTool;
import com.naisa.domain.chat.service.ChatToolAccessService;
import com.naisa.domain.chat.service.ChatToolRegistry;
import com.naisa.domain.chat.service.InteriorSystemPrompt;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

@Component
public class GmsResponsesClient implements AiModelClient {
	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GmsResponsesClient.class);
	private final AiProperties properties;
	private final ChatToolRegistry toolRegistry;
	private final ChatToolAccessService toolAccessService;
	private final InteriorSystemPrompt systemPrompt;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	@Autowired
	public GmsResponsesClient(AiProperties properties, ChatToolRegistry toolRegistry,
		ChatToolAccessService toolAccessService,
		InteriorSystemPrompt systemPrompt, ObjectMapper objectMapper) {
		this(properties, toolRegistry, toolAccessService, systemPrompt, objectMapper,
			HttpClient.newBuilder()
				.connectTimeout(properties.getConnectTimeout())
				.followRedirects(HttpClient.Redirect.NEVER)
				.build());
	}

	GmsResponsesClient(AiProperties properties, ChatToolRegistry toolRegistry,
		ChatToolAccessService toolAccessService, InteriorSystemPrompt systemPrompt,
		ObjectMapper objectMapper, HttpClient httpClient) {
		this.properties = properties;
		this.toolRegistry = toolRegistry;
		this.toolAccessService = toolAccessService;
		this.systemPrompt = systemPrompt;
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
	}

	@Override
	public Answer generate(Request request, Consumer<String> onDelta) {
		return generate(request, onDelta, ignored -> { });
	}

	@Override
	public Answer generate(Request request, Consumer<String> onDelta, Consumer<Event> onEvent) {
		if (!properties.enabled()) {
			throw new BusinessException(ErrorCode.AI_PROVIDER_ERROR, "AI API 키가 설정되지 않았습니다.");
		}
		ArrayNode input = history(request.history());
		int inputTokens = 0;
		int outputTokens = 0;
		int toolCalls = 0;
		List<Integer> rounds = new ArrayList<>();
		Set<String> executedCalls = new HashSet<>();
		StringBuilder answer = new StringBuilder();
		ChatTool.Context toolContext = request.general()
			? new ChatTool.Context(null, request.userId())
			: toolAccessService.authorizedContext(request.projectId(), request.userId());
		long deadline = System.nanoTime() + properties.getAgentTimeout().toNanos();

		while (true) {
			StreamResult result = send(input, onDelta, answer, deadline, request.general());
			inputTokens += result.inputTokens();
			outputTokens += result.outputTokens();
			rounds.add(result.inputTokens());
			if (result.inputTokens() > properties.getMaxInputTokens()) {
				log.warn("AI 요청 하나의 입력 토큰이 한도를 넘었습니다: {} > {} (Tool 호출 {}회째)",
					result.inputTokens(), properties.getMaxInputTokens(), toolCalls);
			}
			if (result.calls().isEmpty()) {
				if (answer.isEmpty()) throw providerError();
				return new Answer(answer.toString(), inputTokens, outputTokens, rounds);
			}
			if (toolCalls + result.calls().size() > properties.getMaxToolCalls()) {
				throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "한 답변의 Tool 호출 한도를 초과했습니다.");
			}
			toolCalls += result.calls().size();
			for (ToolCall call : result.calls()) {
				String signature = call.name() + "\n" + call.arguments();
				if (!executedCalls.add(signature)) {
					throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "동일한 Tool 호출이 반복되었습니다.");
				}
				if (System.nanoTime() >= deadline) throw new BusinessException(ErrorCode.AI_TIMEOUT);
				JsonNode output = toolRegistry.execute(call.name(), call.arguments(), toolContext);
				if (System.nanoTime() >= deadline) throw new BusinessException(ErrorCode.AI_TIMEOUT);
				// 화면에 보낼 부분은 모델에 다시 보내지 않는다. 같은 내용을 두 번 읽히면 토큰만 는다.
				if (output instanceof ObjectNode object && object.get(ChatTool.CLIENT_EVENT) instanceof ObjectNode event) {
					object.remove(ChatTool.CLIENT_EVENT);
					onEvent.accept(new Event(text(event, "name"), event.get("data")));
				}
				ObjectNode functionCall = input.addObject();
				functionCall.put("type", "function_call");
				functionCall.put("call_id", call.callId());
				functionCall.put("name", call.name());
				functionCall.put("arguments", call.arguments());
				ObjectNode item = input.addObject();
				item.put("type", "function_call_output");
				item.put("call_id", call.callId());
				item.put("output", objectMapper.writeValueAsString(output));
			}
		}
	}

	private StreamResult send(ArrayNode input, Consumer<String> onDelta, StringBuilder answer, long deadline,
		boolean general) {
		ObjectNode body = objectMapper.createObjectNode();
		body.put("model", properties.getModel());
		body.put("instructions", systemPrompt.text(general));
		body.set("input", input);
		body.set("tools", toolRegistry.definitions(general));
		body.put("max_output_tokens", properties.getMaxOutputTokens());
		body.put("stream", true);
		body.put("store", properties.isStore());
		Duration remaining = remaining(deadline);
		Duration requestTimeout = properties.getResponseTimeout().compareTo(remaining) < 0
			? properties.getResponseTimeout() : remaining;

		HttpRequest httpRequest = HttpRequest.newBuilder(responsesUri())
			.timeout(requestTimeout)
			.header("Content-Type", "application/json")
			.header("Accept", "text/event-stream")
			.header("Authorization", "Bearer " + properties.getApiKey())
			.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
			.build();
		try {
			HttpResponse<Stream<String>> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofLines());
			try (Stream<String> lines = response.body()) {
				if (response.statusCode() < 200 || response.statusCode() >= 300) throw providerError();
				return readEvents(lines, onDelta, answer);
			}
		}
		catch (java.net.http.HttpTimeoutException exception) {
			throw new BusinessException(ErrorCode.AI_TIMEOUT);
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new BusinessException(ErrorCode.AI_PROVIDER_ERROR, "AI 요청이 취소되었습니다.");
		}
		catch (IOException | RuntimeException exception) {
			if (exception instanceof BusinessException businessException) throw businessException;
			throw providerError();
		}
	}

	private StreamResult readEvents(Stream<String> lines, Consumer<String> onDelta, StringBuilder answer) {
		List<ToolCall> calls = new ArrayList<>();
		String responseId = null;
		int inputTokens = 0;
		int outputTokens = 0;
		for (String line : (Iterable<String>) lines::iterator) {
				if (!line.startsWith("data:")) continue;
				String data = line.substring(5).trim();
				if (data.isEmpty() || data.equals("[DONE]")) continue;
				JsonNode event = objectMapper.readTree(data);
				String type = text(event, "type");
				if ("response.output_text.delta".equals(type)) {
					String delta = text(event, "delta");
					if (delta != null && !delta.isEmpty()) { answer.append(delta); onDelta.accept(delta); }
				}
				else if ("response.output_item.done".equals(type)) {
					JsonNode item = event.get("item");
					if (item != null && "function_call".equals(text(item, "type"))) {
						calls.add(new ToolCall(text(item, "call_id"), text(item, "name"), text(item, "arguments")));
					}
				}
				else if ("response.completed".equals(type)) {
					JsonNode response = event.get("response");
					responseId = text(response, "id");
					JsonNode usage = response == null ? null : response.get("usage");
					inputTokens = integer(usage, "input_tokens");
					outputTokens = integer(usage, "output_tokens");
				}
				else if ("error".equals(type) || "response.failed".equals(type)) throw providerError();
		}
		if (responseId == null) throw providerError();
		return new StreamResult(responseId, calls, inputTokens, outputTokens);
	}

	private ArrayNode history(List<ChatMessage> history) {
		ArrayNode input = objectMapper.createArrayNode();
		List<ChatMessage> selected = new ArrayList<>();
		int estimatedTokens = 0;
		for (int index = history.size() - 1; index >= 0; index--) {
			ChatMessage message = history.get(index);
			int messageTokens = Math.max(1, message.getContent().codePointCount(0, message.getContent().length()));
			if (!selected.isEmpty() && estimatedTokens + messageTokens > properties.getMaxInputTokens()) break;
			selected.add(0, message);
			estimatedTokens += messageTokens;
		}
		for (ChatMessage message : selected) {
			ObjectNode item = input.addObject();
			item.put("role", message.getRole() == ChatRole.USER ? "user" : "assistant");
			item.put("content", message.getContent());
		}
		return input;
	}

	private URI responsesUri() {
		String base = properties.getBaseUrl().toString().replaceAll("/+$", "");
		return URI.create(base + "/responses");
	}

	private static Duration remaining(long deadline) {
		long nanos = deadline - System.nanoTime();
		if (nanos <= 0) throw new BusinessException(ErrorCode.AI_TIMEOUT);
		return Duration.ofNanos(nanos);
	}

	private static String text(JsonNode node, String field) {
		if (node == null) return null;
		JsonNode value = node.get(field);
		return value != null && value.isString() ? value.stringValue() : null;
	}

	private static int integer(JsonNode node, String field) {
		if (node == null) return 0;
		JsonNode value = node.get(field);
		return value != null && value.isNumber() ? value.intValue() : 0;
	}

	private static BusinessException providerError() {
		return new BusinessException(ErrorCode.AI_PROVIDER_ERROR);
	}

	private record ToolCall(String callId, String name, String arguments) { }
	private record StreamResult(String responseId, List<ToolCall> calls, int inputTokens, int outputTokens) { }
}
