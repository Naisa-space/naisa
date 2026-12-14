package com.naisa.domain.workspace.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.domain.PlacementRules;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

import lombok.RequiredArgsConstructor;

/**
 * 남이사 AI가 읽는 워크스페이스 정보. 데이터를 바꾸지 않는 조회만 제공한다.
 *
 * <p>좌표 기준: x는 오른쪽(동쪽), z는 아래쪽(남쪽)이 +, 길이는 mm다. 방 x·z는 방 안쪽 왼쪽 위 모서리, 가구 x·z는
 * 가구 중심점이다. rotation은 위에서 본 시계 방향 각도(0·90·180·270)이고 0이면 가구 정면이 +z를 본다.
 * 문·창의 offset은 벽의 왼쪽 끝(동·서쪽 벽은 위쪽 끝)에서 떨어진 거리다.
 *
 * <p>{@link #findSpaces}와 {@link #findLayout}은 AI가 좌표로 간섭을 직접 계산하다 틀리지 않도록 가구가 놓인 방과
 * 편집 화면과 같은 간섭 결과를 함께 만든다. 이 값을 AI에 어떻게 넘길지는 chat 도메인이 정한다.
 */
@Service
@RequiredArgsConstructor
public class WorkspaceAiQueryService {
	private static final String[] ROOM_NUMBERS = {"x", "z", "width", "depth", "height"};
	private static final String[] OPENING_TEXTS = {"type", "wall"};
	private static final String[] OPENING_NUMBERS = {"offset", "width"};
	private static final String[] FURNITURE_TEXTS = {"id", "kind", "name", "status"};
	private static final String[] FURNITURE_NUMBERS = {"width", "depth", "height", "x", "z"};

	private final ProjectService projectService;
	private final WorkspaceDocumentRepository documentRepository;
	private final ObjectMapper objectMapper;

	/** 저장된 페이지 그대로. 페이지가 없으면 빈 배열이다. */
	@Transactional(readOnly = true)
	public JsonNode findPages(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return documentRepository.find(projectId)
			.map(document -> objectMapper.readTree(document.pages()))
			.orElseGet(() -> objectMapper.createArrayNode());
	}

	/** 페이지별 방의 위치·크기와 문·창. 방이 하나도 없으면 notAvailable이 true다. */
	@Transactional(readOnly = true)
	public ObjectNode findSpaces(Long projectId, Long userId) {
		ObjectNode result = objectMapper.createObjectNode();
		result.put("unit", "mm");
		ArrayNode output = result.putArray("pages");
		boolean hasRooms = false;
		for (JsonNode page : findPages(projectId, userId)) {
			ObjectNode pageOutput = pageHeader(page, output);
			ArrayNode rooms = pageOutput.putArray("rooms");
			for (JsonNode room : array(page.get("rooms"))) {
				hasRooms = true;
				ObjectNode roomOutput = rooms.addObject();
				copyTexts(room, roomOutput, "id", "name");
				copyNumbers(room, roomOutput, ROOM_NUMBERS);
				ArrayNode openings = roomOutput.putArray("openings");
				for (JsonNode opening : array(room.get("openings"))) {
					ObjectNode openingOutput = openings.addObject();
					copyTexts(opening, openingOutput, OPENING_TEXTS);
					copyNumbers(opening, openingOutput, OPENING_NUMBERS);
				}
			}
		}
		result.put("notAvailable", !hasRooms);
		return result;
	}

	/**
	 * 페이지별 가구 규격·위치와 가구가 놓인 방, 간섭 결과. 가구가 하나도 없으면 notAvailable이 true다.
	 * room은 가구 중심점이 있는 방 이름이고 어느 방에도 없으면 null이다. issues는 간섭이 있는 가구에만 있다.
	 */
	@Transactional(readOnly = true)
	public ObjectNode findLayout(Long projectId, Long userId) {
		ObjectNode result = objectMapper.createObjectNode();
		result.put("dimensionUnit", "mm");
		result.put("rotationUnit", "degree");
		ArrayNode output = result.putArray("pages");
		boolean hasFurniture = false;
		for (JsonNode page : findPages(projectId, userId)) {
			ObjectNode pageOutput = pageHeader(page, output);
			Map<String, String> roomNames = new HashMap<>();
			for (JsonNode room : array(page.get("rooms"))) {
				JsonNode id = room.get("id");
				JsonNode name = room.get("name");
				if (id != null && id.isString() && name != null && name.isString()) {
					roomNames.put(id.stringValue(), name.stringValue());
				}
			}
			// 편집 화면처럼 방이 하나도 없으면 간섭을 따지지 않는다. 방을 지우고 남은 가구가 모두 벽 문제로 보이지 않게 한다.
			Map<String, List<PlacementRules.Issue>> issues = !array(page.get("rooms")).iterator().hasNext()
				? Map.of()
				: PlacementRules.findIssues(page);
			ArrayNode furnitureOutput = pageOutput.putArray("furniture");
			for (JsonNode item : array(page.get("furniture"))) {
				hasFurniture = true;
				ObjectNode itemOutput = furnitureOutput.addObject();
				copyTexts(item, itemOutput, FURNITURE_TEXTS);
				copyInteger(item, itemOutput, "number");
				copyNumbers(item, itemOutput, FURNITURE_NUMBERS);
				copyInteger(item, itemOutput, "rotation");
				// 방 ID(UUID)는 가구 100개면 토큰이 수천 개 늘어 이름만 넘긴다.
				itemOutput.put("room", PlacementRules.findRoomId(item, page).map(roomNames::get).orElse(null));
				JsonNode id = item.get("id");
				List<PlacementRules.Issue> found = id != null && id.isString()
					? issues.getOrDefault(id.stringValue(), List.of())
					: List.of();
				if (!found.isEmpty()) {
					ArrayNode issueOutput = itemOutput.putArray("issues");
					for (PlacementRules.Issue issue : found) {
						issueOutput.addObject().put("type", issue.type()).put("message", issue.message());
					}
				}
			}
		}
		result.put("notAvailable", !hasFurniture);
		return result;
	}

	private static ObjectNode pageHeader(JsonNode page, ArrayNode output) {
		ObjectNode pageOutput = output.addObject();
		copyTexts(page, pageOutput, "id", "name");
		return pageOutput;
	}

	private static Iterable<JsonNode> array(JsonNode node) {
		return node != null && node.isArray() ? node : List.of();
	}

	private static void copyTexts(JsonNode from, ObjectNode to, String... fields) {
		for (String field : fields) {
			JsonNode value = from.get(field);
			if (value != null && value.isString()) {
				to.put(field, value.stringValue());
			}
		}
	}

	/** 저장할 때 검사한 값이라 비어 있지 않지만, 비어 있으면 추정하지 않도록 null로 둔다. */
	private static void copyNumbers(JsonNode from, ObjectNode to, String... fields) {
		for (String field : fields) {
			JsonNode value = from.get(field);
			if (value != null && value.isNumber()) {
				to.put(field, value.doubleValue());
			} else {
				to.putNull(field);
			}
		}
	}

	private static void copyInteger(JsonNode from, ObjectNode to, String field) {
		JsonNode value = from.get(field);
		if (value != null && value.isNumber()) {
			to.put(field, value.intValue());
		} else {
			to.putNull(field);
		}
	}
}
