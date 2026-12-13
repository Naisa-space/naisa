package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FurnitureLayoutTool implements ChatTool {
	private static final String[] TEXT_FIELDS = {"id", "kind", "name", "status"};
	private static final String[] NUMBER_FIELDS = {"number", "width", "depth", "height", "x", "z", "rotation"};
	private final WorkspaceAiQueryService workspaceQueryService;
	private final ObjectMapper objectMapper;

	@Override public String name() { return "get_furniture_layout"; }
	@Override public String description() { return "현재 워크스페이스의 가구 규격, 위치, 회전, 보유 상태를 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		JsonNode pages = workspaceQueryService.findPages(context.projectId(), context.userId());
		ObjectNode result = objectMapper.createObjectNode();
		result.put("dimensionUnit", "mm");
		result.put("rotationUnit", "degree");
		ArrayNode output = result.putArray("pages");
		boolean hasFurniture = false;
		for (JsonNode page : pages) {
			ObjectNode pageOutput = output.addObject();
			JsonNode pageId = page.get("id"); if (pageId != null && pageId.isString()) pageOutput.put("id", pageId.stringValue());
			JsonNode pageName = page.get("name"); if (pageName != null && pageName.isString()) pageOutput.put("name", pageName.stringValue());
			ArrayNode furnitureOutput = pageOutput.putArray("furniture");
			JsonNode furniture = page.get("furniture");
			if (furniture != null && furniture.isArray()) for (JsonNode item : furniture) {
				hasFurniture = true;
				ObjectNode itemOutput = furnitureOutput.addObject();
				for (String field : TEXT_FIELDS) {
					JsonNode value = item.get(field); if (value != null && value.isString()) itemOutput.put(field, value.stringValue());
				}
				for (String field : NUMBER_FIELDS) {
					JsonNode value = item.get(field); if (value != null && value.isNumber()) itemOutput.put(field, value.doubleValue());
				}
			}
		}
		result.put("notAvailable", !hasFurniture);
		return result;
	}
}
