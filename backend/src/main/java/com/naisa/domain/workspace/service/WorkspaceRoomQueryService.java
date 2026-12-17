package com.naisa.domain.workspace.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WorkspaceRoomQueryService {

	private final ProjectService projectService;
	private final WorkspaceDocumentRepository documentRepository;
	private final ObjectMapper objectMapper;

	@Transactional(readOnly = true)
	public List<RoomSummary> findAll(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		JsonNode pages = documentRepository.find(projectId)
			.map(document -> objectMapper.readTree(document.pages()))
			.orElseGet(objectMapper::createArrayNode);
		Map<String, RoomSummary> unique = new LinkedHashMap<>();
		for (JsonNode page : pages) {
			for (JsonNode room : array(page.get("rooms"))) {
				String id = text(room, "id");
				String name = text(room, "name");
				if (id != null && name != null) {
					unique.putIfAbsent(id, new RoomSummary(id, name));
				}
			}
		}
		return List.copyOf(unique.values());
	}

	@Transactional(readOnly = true)
	public Optional<RoomSummary> find(Long projectId, Long userId, String roomId) {
		return findAll(projectId, userId).stream().filter(room -> room.id().equals(roomId)).findFirst();
	}

	private static Iterable<JsonNode> array(JsonNode node) {
		return node != null && node.isArray() ? node : List.of();
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isString() ? value.stringValue() : null;
	}

	public record RoomSummary(String id, String name) {
	}
}
