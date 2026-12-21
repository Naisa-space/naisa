package com.naisa.domain.workspace.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import tools.jackson.databind.JsonNode;

/**
 * 저장된 페이지에서 가구 간섭을 찾는다. 화면의 {@code frontend/src/entities/workspace/lib/geometry.ts}와
 * 같은 규칙이다. 규칙을 바꾸면 두 곳을 함께 바꾸고 같은 예로 테스트한다.
 *
 * <p>평면 좌표는 x(오른쪽 +), z(아래쪽 +), 길이는 mm다. 방 x·z는 방 안쪽 왼쪽 위 모서리, 가구 x·z는 중심점이다.
 * 회전은 위에서 본 시계 방향 각도이고 0이면 가구 정면이 아래쪽(+z)을 본다.
 */
public final class PlacementRules {

	/** 러그처럼 위에 다른 가구를 올릴 수 있는 높이 */
	private static final double FLAT_HEIGHT = 30;
	/** 프론트엔드 geometry.ts의 WALL_THICKNESS와 같다. */
	private static final double WALL_THICKNESS = 120;

	private PlacementRules() {
	}

	public record Issue(String type, String message) {
	}

	record Rect(double left, double top, double right, double bottom) {

		/** 맞닿는 것은 허용하고 겹칠 때만 true */
		boolean overlaps(Rect other) {
			return left < other.right && other.left < right && top < other.bottom && other.top < bottom;
		}

		boolean contains(Rect inner) {
			return inner.left >= left && inner.right <= right && inner.top >= top && inner.bottom <= bottom;
		}

		boolean containsPoint(double x, double z) {
			return x >= left && x <= right && z >= top && z <= bottom;
		}
	}

	private record Room(String id, String name, Rect rect, List<Rect> doors) {
	}

	private record Item(String id, String label, double height, Rect footprint) {
	}

	/** 가구 ID별 간섭 목록. 간섭이 없는 가구는 들어 있지 않다. 저장을 막지 않고 안내에만 쓴다. */
	public static Map<String, List<Issue>> findIssues(JsonNode page) {
		List<Room> rooms = rooms(page);
		List<Item> items = items(page);
		Map<String, List<Issue>> issues = new LinkedHashMap<>();
		for (Item item : items) {
			List<Issue> found = new ArrayList<>();
			if (rooms.stream().noneMatch(room -> room.rect().contains(item.footprint()))) {
				found.add(new Issue("collision", "벽과 겹치거나 방 밖에 있어요"));
			}
			if (item.height() > FLAT_HEIGHT) {
				for (Item other : items) {
					if (other.id().equals(item.id()) || other.height() <= FLAT_HEIGHT) {
						continue;
					}
					if (item.footprint().overlaps(other.footprint())) {
						found.add(new Issue("collision", other.label() + " 자리와 겹쳐요"));
					}
				}
				rooms.stream()
					.filter(room -> room.doors().stream().anyMatch(door -> door.overlaps(item.footprint())))
					.findFirst()
					.ifPresent(room -> found.add(new Issue("door", room.name() + " 문이 열리는 자리예요")));
			}
			if (!found.isEmpty()) {
				issues.put(item.id(), found);
			}
		}
		return issues;
	}

	/** 가구 중심점이 들어 있는 첫 방의 ID. 화면에서 가구를 끌 때 기준으로 삼는 방과 같다. */
	public static Optional<String> findRoomId(JsonNode furniture, JsonNode page) {
		Double x = number(furniture, "x");
		Double z = number(furniture, "z");
		if (x == null || z == null) {
			return Optional.empty();
		}
		return rooms(page).stream()
			.filter(room -> room.rect().containsPoint(x, z))
			.map(Room::id)
			.findFirst();
	}

	/** 회전까지 반영한, 바닥에서 차지하는 영역 */
	static Rect footprint(double x, double z, double width, double depth, int rotation) {
		boolean turned = rotation % 180 != 0;
		double occupiedWidth = turned ? depth : width;
		double occupiedDepth = turned ? width : depth;
		return new Rect(x - occupiedWidth / 2, z - occupiedDepth / 2, x + occupiedWidth / 2, z + occupiedDepth / 2);
	}

	/** 문이 지나가는 영역(문 폭의 정사각형으로 본다). 안쪽으로 열리면 방 안, 바깥으로 열리면 벽 너머에 둔다. */
	static List<Rect> doorAreas(Rect room, JsonNode openings) {
		List<Rect> areas = new ArrayList<>();
		for (JsonNode opening : array(openings)) {
			String wall = text(opening, "wall");
			Double offset = number(opening, "offset");
			Double width = number(opening, "width");
			if (!"door".equals(text(opening, "type")) || wall == null || offset == null || width == null) {
				continue;
			}
			boolean out = "out".equals(text(opening, "swing"));
			double left = room.left();
			double top = room.top();
			if (wall.equals("north") || wall.equals("south")) {
				left += offset;
			} else {
				top += offset;
			}
			switch (wall) {
				case "north" -> top = out ? room.top() - WALL_THICKNESS - width : room.top();
				case "south" -> top = out ? room.bottom() + WALL_THICKNESS : room.bottom() - width;
				case "west" -> left = out ? room.left() - WALL_THICKNESS - width : room.left();
				case "east" -> left = out ? room.right() + WALL_THICKNESS : room.right() - width;
				default -> {
				}
			}
			areas.add(new Rect(left, top, left + width, top + width));
		}
		return areas;
	}

	private static List<Room> rooms(JsonNode page) {
		List<Room> rooms = new ArrayList<>();
		for (JsonNode room : array(page.get("rooms"))) {
			Double x = number(room, "x");
			Double z = number(room, "z");
			Double width = number(room, "width");
			Double depth = number(room, "depth");
			if (x == null || z == null || width == null || depth == null) {
				continue;
			}
			Rect rect = new Rect(x, z, x + width, z + depth);
			rooms.add(new Room(text(room, "id"), text(room, "name"), rect, doorAreas(rect, room.get("openings"))));
		}
		return rooms;
	}

	private static List<Item> items(JsonNode page) {
		List<Item> items = new ArrayList<>();
		for (JsonNode item : array(page.get("furniture"))) {
			String id = text(item, "id");
			Double x = number(item, "x");
			Double z = number(item, "z");
			Double width = number(item, "width");
			Double depth = number(item, "depth");
			Double height = number(item, "height");
			Double rotation = number(item, "rotation");
			if (id == null || x == null || z == null || width == null || depth == null || height == null) {
				continue;
			}
			Double number = number(item, "number");
			String label = (number == null ? "" : String.format("%02d ", number.intValue())) + text(item, "name");
			Rect footprint = footprint(x, z, width, depth, rotation == null ? 0 : rotation.intValue());
			items.add(new Item(id, label, height, footprint));
		}
		return items;
	}

	private static Iterable<JsonNode> array(JsonNode node) {
		return node != null && node.isArray() ? node : List.of();
	}

	private static Double number(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isNumber() ? value.doubleValue() : null;
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isString() ? value.stringValue() : null;
	}
}
