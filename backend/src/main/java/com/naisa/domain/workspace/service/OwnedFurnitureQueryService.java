package com.naisa.domain.workspace.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.domain.PlacementRules;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

import lombok.RequiredArgsConstructor;

/** 다른 도메인이 읽을 수 있는 보유 가구 스냅샷. 워크스페이스 저장소는 이 서비스 밖으로 노출하지 않는다. */
@Service
@RequiredArgsConstructor
public class OwnedFurnitureQueryService {

	private final ProjectService projectService;
	private final WorkspaceDocumentRepository documentRepository;
	private final ObjectMapper objectMapper;

	@Transactional(readOnly = true)
	public List<OwnedFurniture> findAll(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		JsonNode pages = documentRepository.find(projectId)
			.map(document -> objectMapper.readTree(document.pages()))
			.orElseGet(objectMapper::createArrayNode);
		Map<String, OwnedFurniture> unique = new LinkedHashMap<>();
		for (JsonNode page : pages) {
			Map<String, String> roomNames = roomNames(page);
			for (JsonNode item : array(page.get("furniture"))) {
				if (!"OWNED".equals(text(item, "status"))) {
					continue;
				}
				String id = text(item, "id");
				if (id == null) {
					continue;
				}
				String roomId = PlacementRules.findRoomId(item, page).orElse(null);
				unique.putIfAbsent(id, new OwnedFurniture(id, text(item, "kind"), text(item, "name"), roomId,
					roomNames.get(roomId), decimal(item, "width"), decimal(item, "depth"), decimal(item, "height")));
			}
		}
		return List.copyOf(unique.values());
	}

	private static Map<String, String> roomNames(JsonNode page) {
		Map<String, String> names = new LinkedHashMap<>();
		for (JsonNode room : array(page.get("rooms"))) {
			String id = text(room, "id");
			String name = text(room, "name");
			if (id != null && name != null) {
				names.put(id, name);
			}
		}
		return names;
	}

	private static Iterable<JsonNode> array(JsonNode node) {
		return node != null && node.isArray() ? node : List.of();
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isString() ? value.stringValue() : null;
	}

	private static BigDecimal decimal(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isNumber() ? value.decimalValue() : null;
	}

	public record OwnedFurniture(String id, String furnitureKind, String name, String roomId, String roomName,
		BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm) {
	}
}
