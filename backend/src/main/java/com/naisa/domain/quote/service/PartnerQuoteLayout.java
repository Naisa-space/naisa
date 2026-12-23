package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * 업체가 보는 배치도. 게시할 때 고정한 저장 버전에서 공개 배치도 링크(/api/public/layout-shares)와 같은 항목만 옮긴다.
 * 저장 형식에 새 항목이 생겨도 여기에 적은 것만 나가며, 평면도 원본 이미지와 버전 ID는 담지 않는다.
 */
public record PartnerQuoteLayout(LocalDateTime pinnedAt, int pageCount, JsonNode pages) {

	private static final List<String> PAGE = List.of("id", "name", "wallpaper");
	private static final List<String> FLOOR_PLAN = List.of("width", "depth");
	private static final List<String> ROOM = List.of("id", "name", "width", "depth", "height", "x", "z", "openTo");
	private static final List<String> OPENING = List.of("type", "wall", "offset", "width", "hinge", "swing",
		"doorType");
	private static final List<String> FURNITURE = List.of("id", "number", "kind", "name", "status", "width", "depth",
		"height", "x", "z", "rotation");

	static PartnerQuoteLayout of(LocalDateTime pinnedAt, JsonNode pages) {
		ArrayNode result = JsonNodeFactory.instance.arrayNode();
		for (JsonNode page : pages) {
			ObjectNode copy = pick(page, PAGE);
			JsonNode plan = page.get("floorPlan");
			copy.set("floorPlan", plan == null || plan.isNull() ? JsonNodeFactory.instance.nullNode()
				: pick(plan, FLOOR_PLAN));
			ArrayNode rooms = copy.putArray("rooms");
			for (JsonNode room : page.path("rooms")) {
				ObjectNode roomCopy = pick(room, ROOM);
				ArrayNode openings = roomCopy.putArray("openings");
				room.path("openings").forEach(opening -> openings.add(pick(opening, OPENING)));
				rooms.add(roomCopy);
			}
			ArrayNode furniture = copy.putArray("furniture");
			page.path("furniture").forEach(item -> furniture.add(pick(item, FURNITURE)));
			result.add(copy);
		}
		return new PartnerQuoteLayout(pinnedAt, result.size(), result);
	}

	private static ObjectNode pick(JsonNode source, List<String> fields) {
		ObjectNode copy = JsonNodeFactory.instance.objectNode();
		for (String field : fields) {
			if (source.has(field)) copy.set(field, source.get(field));
		}
		return copy;
	}
}
