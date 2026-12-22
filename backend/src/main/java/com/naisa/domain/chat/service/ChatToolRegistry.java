package com.naisa.domain.chat.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

@Component
public class ChatToolRegistry {
	private final Map<String, ChatTool> tools;
	private final ObjectMapper objectMapper;

	public ChatToolRegistry(List<ChatTool> tools, ObjectMapper objectMapper) {
		this.tools = tools.stream().collect(Collectors.toUnmodifiableMap(ChatTool::name, Function.identity()));
		this.objectMapper = objectMapper;
	}

	/** 일반 상담(프로젝트 없음)에서 쓰는 Tool. 프로젝트 데이터를 읽지 않는 것만 둔다. */
	public static final java.util.Set<String> GENERAL_TOOLS = java.util.Set.of(SearchKnowledgeTool.NAME);

	public ArrayNode definitions() {
		return definitions(false);
	}

	public ArrayNode definitions(boolean general) {
		ArrayNode definitions = objectMapper.createArrayNode();
		tools.values().stream()
			.filter(tool -> !general || GENERAL_TOOLS.contains(tool.name()))
			.sorted((left, right) -> left.name().compareTo(right.name()))
			.forEach(tool -> {
			ObjectNode definition = definitions.addObject();
			definition.put("type", "function");
			definition.put("name", tool.name());
			definition.put("description", tool.description());
			definition.put("strict", true);
			if (tool.parameters() != null) {
				definition.set("parameters", tool.parameters().deepCopy());
				return;
			}
			ObjectNode parameters = definition.putObject("parameters");
			parameters.put("type", "object");
			parameters.putObject("properties");
			parameters.putArray("required");
			parameters.put("additionalProperties", false);
		});
		return definitions;
	}

	public JsonNode execute(String name, String arguments, ChatTool.Context context) {
		ChatTool tool = tools.get(name);
		// 일반 상담에서는 프로젝트가 없으므로, 모델이 목록에 없는 Tool을 불러도 실행하지 않는다.
		if (tool != null && context.projectId() == null && !GENERAL_TOOLS.contains(name)) tool = null;
		if (tool == null) {
			throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "등록되지 않은 AI Tool입니다.");
		}
		JsonNode parsed;
		try {
			parsed = objectMapper.readTree(arguments);
		}
		catch (RuntimeException exception) {
			throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "AI Tool 인자가 올바르지 않습니다.");
		}
		if (parsed == null || !parsed.isObject()) {
			throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "AI Tool 인자가 올바르지 않습니다.");
		}
		if (tool.parameters() != null) {
			return tool.execute(context, parsed);
		}
		if (!parsed.isEmpty()) {
			throw new BusinessException(ErrorCode.AI_INVALID_REQUEST, "AI Tool은 사용자 범위 인자를 받을 수 없습니다.");
		}
		return tool.execute(context);
	}
}
