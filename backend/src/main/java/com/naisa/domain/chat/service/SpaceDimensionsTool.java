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
public class SpaceDimensionsTool implements ChatTool {
	private final WorkspaceAiQueryService workspaceQueryService;
	private final ObjectMapper objectMapper;

	@Override public String name() { return "get_space_dimensions"; }
	@Override public String description() { return "현재 워크스페이스에 저장된 페이지와 방의 가로·깊이·높이를 mm 단위로 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		JsonNode pages = workspaceQueryService.findPages(context.projectId(), context.userId());
		ObjectNode result = objectMapper.createObjectNode();
		result.put("unit", "mm");
		ArrayNode output = result.putArray("pages");
		boolean hasRooms = false;
		for (JsonNode page : pages) {
			ObjectNode pageOutput = output.addObject();
			copyText(page, pageOutput, "id");
			copyText(page, pageOutput, "name");
			ArrayNode rooms = pageOutput.putArray("rooms");
			JsonNode sourceRooms = page.get("rooms");
			if (sourceRooms != null && sourceRooms.isArray()) for (JsonNode room : sourceRooms) {
				hasRooms = true;
				ObjectNode roomOutput = rooms.addObject();
				copyText(room, roomOutput, "id");
				copyText(room, roomOutput, "name");
				copyNumber(room, roomOutput, "width");
				copyNumber(room, roomOutput, "depth");
				copyNumber(room, roomOutput, "height");
			}
		}
		result.put("notAvailable", !hasRooms);
		return result;
	}

	private static void copyText(JsonNode from, ObjectNode to, String field) {
		JsonNode value = from.get(field); if (value != null && value.isString()) to.put(field, value.stringValue());
	}
	private static void copyNumber(JsonNode from, ObjectNode to, String field) {
		JsonNode value = from.get(field); if (value != null && value.isNumber()) to.put(field, value.doubleValue());
		else to.putNull(field);
	}
}
