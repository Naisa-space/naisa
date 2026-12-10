package com.naisa.domain.workspace.domain;

import java.util.List;
import java.util.Set;

/**
 * 저장할 수 있는 페이지의 형식. 길이와 좌표는 mm다.
 * 한 사람이 보낸 잘못된 값이 다른 사람의 화면까지 전달되지 않도록 저장 전에 이 형식으로 검사한다.
 */
record PageContent(String id, String name, String wallpaper, FloorPlan floorPlan, List<Room> rooms,
	List<Furniture> furniture) {

	private static final Set<String> WALLPAPERS =
		Set.of("ivory", "white", "gray", "sand", "blush", "sky", "lily", "aloe");
	private static final int MAX_ROOMS = 100;
	private static final int MAX_FURNITURE = 500;

	PageContent {
		requireId(id);
		requireText(name, 30);
		require(wallpaper != null && WALLPAPERS.contains(wallpaper), "벽지");
		require(rooms != null && rooms.size() <= MAX_ROOMS, "방 개수");
		require(furniture != null && furniture.size() <= MAX_FURNITURE, "가구 개수");
	}

	record FloorPlan(String imageId, Double width, Double depth) {

		FloorPlan {
			requireId(imageId);
			requireLength(width);
			requireLength(depth);
		}
	}

	record Room(String id, String name, Double width, Double depth, Double height, Double x, Double z,
		List<Opening> openings) {

		Room {
			requireId(id);
			requireText(name, 20);
			requireLength(width);
			requireLength(depth);
			requireLength(height);
			requirePosition(x);
			requirePosition(z);
			require(openings != null && openings.size() <= 50, "문과 창 개수");
		}
	}

	record Opening(String type, String wall, Double offset, Double width) {

		private static final Set<String> TYPES = Set.of("door", "window");
		private static final Set<String> WALLS = Set.of("north", "east", "south", "west");

		Opening {
			require(type != null && TYPES.contains(type), "문과 창 종류");
			require(wall != null && WALLS.contains(wall), "벽 방향");
			requirePosition(offset);
			requireLength(width);
		}
	}

	record Furniture(String id, Integer number, String kind, String name, String status, Double width, Double depth,
		Double height, Double x, Double z, Integer rotation) {

		private static final Set<String> KINDS = Set.of("sofa", "bed", "table", "desk", "chair", "wardrobe", "shelf",
			"tv", "fridge", "lamp", "plant", "rug", "box", "armchair", "dining", "nightstand", "drawer", "vanity",
			"mirror", "hanger", "curtain", "aircon", "washer", "shoerack");
		private static final Set<String> STATUSES = Set.of("OWNED", "PLANNED", "DISPOSAL");
		private static final Set<Integer> ROTATIONS = Set.of(0, 90, 180, 270);

		Furniture {
			requireId(id);
			require(number != null && number > 0, "가구 번호");
			require(kind != null && KINDS.contains(kind), "가구 종류");
			requireText(name, 30);
			require(status != null && STATUSES.contains(status), "가구 상태");
			requireLength(width);
			requireLength(depth);
			requireLength(height);
			requirePosition(x);
			requirePosition(z);
			require(rotation != null && ROTATIONS.contains(rotation), "회전");
		}
	}

	private static void requireId(String id) {
		require(id != null && id.matches("[0-9A-Za-z-]{1,64}"), "ID");
	}

	private static void requireText(String text, int max) {
		require(text != null && !text.isBlank() && text.length() <= max, "이름");
	}

	private static void requireLength(Double length) {
		require(length != null && length > 0 && length <= 1_000_000, "길이");
	}

	private static void requirePosition(Double position) {
		require(position != null && Math.abs(position) <= 10_000_000, "위치");
	}

	private static void require(boolean valid, String field) {
		if (!valid) {
			throw new InvalidEditException(field + " 값이 올바르지 않습니다.");
		}
	}
}
