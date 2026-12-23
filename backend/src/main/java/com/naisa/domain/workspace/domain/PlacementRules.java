package com.naisa.domain.workspace.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;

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
	/** 벽 두께 두 배 안에 있는 두 방은 맞닿은 것으로 본다. */
	private static final double TOUCH_DISTANCE = WALL_THICKNESS * 2;
	/**
	 * 문이 열리며 바닥을 쓰는 깊이(문 폭에 곱한다). 여닫이는 문 폭만큼, 양여닫이·접이문은 절반,
	 * 미닫이와 문 없는 출입구는 쓰지 않는다. 문 종류가 없으면 여닫이다.
	 */
	private static final Map<String, Double> DOOR_REACH = Map.of("swing", 1.0, "double", 0.5, "sliding", 0.0,
		"folding", 0.5, "open", 0.0);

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

	/** openTo는 벽 없이 이어진 옆방 ID다. */
	private record Room(String id, String name, Rect rect, List<Rect> doors, List<String> openTo) {

		boolean openTo(Room other) {
			return !Objects.equals(id, other.id) && (openTo.contains(other.id) || other.openTo.contains(id));
		}
	}

	private record Item(String id, String label, double height, Rect footprint) {
	}

	/** 가구 ID별 간섭 목록. 간섭이 없는 가구는 들어 있지 않다. 저장을 막지 않고 안내에만 쓴다. */
	public static Map<String, List<Issue>> findIssues(JsonNode page) {
		List<Room> rooms = rooms(page);
		List<Item> items = items(page);
		// 벽 없이 이어진 방들은 한 공간으로 보고, 경계를 걸친 가구도 방 안으로 본다.
		List<List<Rect>> spaces = spaces(rooms);
		Map<String, List<Issue>> issues = new LinkedHashMap<>();
		for (Item item : items) {
			List<Issue> found = new ArrayList<>();
			if (spaces.stream().noneMatch(space -> covers(space, item.footprint()))) {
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

	/**
	 * 문이 지나가는 영역. 벽을 따라 문 폭, 벽에서 문 종류별 깊이를 쓴다. 안쪽으로 열리면 방 안,
	 * 바깥으로 열리면 벽 너머에 둔다. 미닫이·문 없는 출입구는 영역이 없다.
	 */
	static List<Rect> doorAreas(Rect room, JsonNode openings) {
		List<Rect> areas = new ArrayList<>();
		for (JsonNode opening : array(openings)) {
			String wall = text(opening, "wall");
			Double offset = number(opening, "offset");
			Double width = number(opening, "width");
			if (!"door".equals(text(opening, "type")) || wall == null || offset == null || width == null) {
				continue;
			}
			String type = text(opening, "doorType");
			double reach = width * DOOR_REACH.getOrDefault(type == null ? "swing" : type, 1.0);
			if (reach <= 0) {
				continue;
			}
			boolean out = "out".equals(text(opening, "swing"));
			boolean horizontal = wall.equals("north") || wall.equals("south");
			double left = room.left();
			double top = room.top();
			if (horizontal) {
				left += offset;
			} else {
				top += offset;
			}
			switch (wall) {
				case "north" -> top = out ? room.top() - WALL_THICKNESS - reach : room.top();
				case "south" -> top = out ? room.bottom() + WALL_THICKNESS : room.bottom() - reach;
				case "west" -> left = out ? room.left() - WALL_THICKNESS - reach : room.left();
				case "east" -> left = out ? room.right() + WALL_THICKNESS : room.right() - reach;
				default -> {
				}
			}
			areas.add(horizontal ? new Rect(left, top, left + width, top + reach)
				: new Rect(left, top, left + reach, top + width));
		}
		return areas;
	}

	/** 두 방이 맞닿은 경계의 벽 자리. 맞닿지 않으면 null, 틈이 없으면 폭이 0이다. 화면 sharedEdge와 같은 순서로 본다. */
	static Rect edgeBetween(Rect room, Rect other) {
		double rowFrom = Math.max(room.top(), other.top());
		double rowTo = Math.min(room.bottom(), other.bottom());
		if (rowTo > rowFrom) {
			double east = other.left() - room.right();
			if (Math.abs(east) <= TOUCH_DISTANCE) {
				return new Rect(room.right(), rowFrom, room.right() + Math.max(0, east), rowTo);
			}
			double west = room.left() - other.right();
			if (Math.abs(west) <= TOUCH_DISTANCE) {
				return new Rect(room.left() - Math.max(0, west), rowFrom, room.left(), rowTo);
			}
		}
		double columnFrom = Math.max(room.left(), other.left());
		double columnTo = Math.min(room.right(), other.right());
		if (columnTo > columnFrom) {
			double south = other.top() - room.bottom();
			if (Math.abs(south) <= TOUCH_DISTANCE) {
				return new Rect(columnFrom, room.bottom(), columnTo, room.bottom() + Math.max(0, south));
			}
			double north = room.top() - other.bottom();
			if (Math.abs(north) <= TOUCH_DISTANCE) {
				return new Rect(columnFrom, room.top() - Math.max(0, north), columnTo, room.top());
			}
		}
		return null;
	}

	/** 벽 없이 이어진 방끼리 묶은 공간. 공간마다 방 사각형과 그 사이 벽 자리를 담는다. 이어진 방이 없으면 혼자 한 공간이다. */
	private static List<List<Rect>> spaces(List<Room> rooms) {
		int[] parent = new int[rooms.size()];
		for (int i = 0; i < parent.length; i++) {
			parent[i] = i;
		}
		List<Integer> owners = new ArrayList<>();
		List<Rect> strips = new ArrayList<>();
		for (int i = 0; i < rooms.size(); i++) {
			for (int j = i + 1; j < rooms.size(); j++) {
				if (!rooms.get(i).openTo(rooms.get(j))) {
					continue;
				}
				Rect strip = edgeBetween(rooms.get(i).rect(), rooms.get(j).rect());
				if (strip == null) {
					continue;
				}
				parent[root(parent, j)] = root(parent, i);
				owners.add(i);
				strips.add(strip);
			}
		}
		Map<Integer, List<Rect>> spaces = new LinkedHashMap<>();
		for (int i = 0; i < rooms.size(); i++) {
			spaces.computeIfAbsent(root(parent, i), key -> new ArrayList<>()).add(rooms.get(i).rect());
		}
		for (int k = 0; k < strips.size(); k++) {
			spaces.get(root(parent, owners.get(k))).add(strips.get(k));
		}
		return List.copyOf(spaces.values());
	}

	private static int root(int[] parent, int index) {
		while (parent[index] != index) {
			parent[index] = parent[parent[index]];
			index = parent[index];
		}
		return index;
	}

	/** 사각형들을 합친 영역이 inner를 빈틈없이 덮는지 */
	static boolean covers(List<Rect> rects, Rect inner) {
		if (rects.stream().anyMatch(outer -> outer.contains(inner))) {
			return true;
		}
		TreeSet<Double> xs = new TreeSet<>(List.of(inner.left(), inner.right()));
		TreeSet<Double> zs = new TreeSet<>(List.of(inner.top(), inner.bottom()));
		for (Rect rect : rects) {
			for (double x : new double[] {rect.left(), rect.right()}) {
				if (x > inner.left() && x < inner.right()) {
					xs.add(x);
				}
			}
			for (double z : new double[] {rect.top(), rect.bottom()}) {
				if (z > inner.top() && z < inner.bottom()) {
					zs.add(z);
				}
			}
		}
		List<Double> xList = List.copyOf(xs);
		List<Double> zList = List.copyOf(zs);
		for (int i = 1; i < xList.size(); i++) {
			for (int j = 1; j < zList.size(); j++) {
				double x = (xList.get(i - 1) + xList.get(i)) / 2;
				double z = (zList.get(j - 1) + zList.get(j)) / 2;
				if (rects.stream().noneMatch(rect -> rect.containsPoint(x, z))) {
					return false;
				}
			}
		}
		return true;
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
			List<String> openTo = new ArrayList<>();
			for (JsonNode id : array(room.get("openTo"))) {
				if (id.isString()) {
					openTo.add(id.stringValue());
				}
			}
			rooms.add(new Room(text(room, "id"), text(room, "name"), rect, doorAreas(rect, room.get("openings")),
				openTo));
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
