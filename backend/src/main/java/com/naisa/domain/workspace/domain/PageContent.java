package com.naisa.domain.workspace.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * 저장할 수 있는 페이지의 형식. 길이와 좌표는 mm다.
 * 한 사람이 보낸 잘못된 값이 다른 사람의 화면까지 전달되지 않도록 저장 전에 이 형식으로 검사한다.
 */
/**
 * @param north 실제 북쪽 방향. 도면 위쪽에서 시계 방향 각도(0 이상 360 미만). 없으면 위쪽이 북쪽이다.
 * @param note  페이지 메모. AI 추천안으로 만든 페이지에는 추천 요약과 가구별 이유가 들어간다. 없을 수 있다.
 */
record PageContent(String id, String name, String wallpaper, FloorPlan floorPlan, List<Room> rooms,
	List<Furniture> furniture, Double north, String note) {

	private static final Set<String> WALLPAPERS =
		Set.of("ivory", "white", "gray", "sand", "blush", "sky", "lily", "aloe");
	private static final int MAX_ROOMS = 100;
	private static final int MAX_FURNITURE = 500;
	/** 추천 요약 200자 + 가구 10개의 이유 100자씩이 들어가는 길이. */
	static final int NOTE_MAX = 1_500;

	PageContent {
		requireId(id);
		requireText(name, 30);
		require(wallpaper != null && WALLPAPERS.contains(wallpaper), "벽지");
		requireItems(rooms, MAX_ROOMS, "방 목록");
		requireItems(furniture, MAX_FURNITURE, "가구 목록");
		requireUnique(rooms, Room::id);
		requireUnique(furniture, Furniture::id);
		require(north == null || north >= 0 && north < 360, "북쪽 방향");
		require(note == null || note.length() <= NOTE_MAX, "페이지 메모");
	}

	record FloorPlan(String imageId, Double width, Double depth) {

		FloorPlan {
			requireId(imageId);
			requireLength(width);
			requireLength(depth);
		}
	}

	/**
	 * @param type    원래 공간 종류(방, 욕실…). 이름을 바꿔도 무슨 공간인지 보여 주려고 남긴다. 없을 수 있다.
	 * @param outlets 넣은 콘센트. 넣지 않았으면 없다.
	 * @param openTo  벽 없이 이어진 옆방 ID. 한쪽 방에만 적혀 있어도 이어진 것으로 본다. 없을 수 있다.
	 */
	record Room(String id, String name, String type, Double width, Double depth, Double height, Double x, Double z,
		List<Opening> openings, List<Outlet> outlets, List<String> openTo) {

		Room {
			requireId(id);
			requireText(name, 20);
			require(type == null || !type.isBlank() && type.length() <= 20, "방 종류");
			requireLength(width);
			requireLength(depth);
			requireLength(height);
			requirePosition(x);
			requirePosition(z);
			requireItems(openings, 50, "문과 창 목록");
			require(outlets == null || outlets.size() <= 30 && outlets.stream().noneMatch(Objects::isNull), "콘센트 목록");
			require(openTo == null || openTo.size() <= MAX_ROOMS && openTo.stream().allMatch(PageContent::isId),
				"이어진 방 목록");
		}
	}

	record Outlet(String wall, Double offset) {

		Outlet {
			require(wall != null && Opening.WALLS.contains(wall), "콘센트 벽 방향");
			requirePosition(offset);
		}
	}

	/**
	 * hinge·swing은 문의 경첩 쪽(start·end)과 열리는 쪽(in·out). 없으면 start·in으로 본다.
	 * doorType은 문 종류(여닫이 swing·양여닫이 double·미닫이 sliding·접이문 folding·문 없는 출입구 open). 없으면 swing.
	 */
	record Opening(String type, String wall, Double offset, Double width, String hinge, String swing,
		String doorType) {

		private static final Set<String> TYPES = Set.of("door", "window");
		private static final Set<String> WALLS = Set.of("north", "east", "south", "west");
		private static final Set<String> HINGES = Set.of("start", "end");
		private static final Set<String> SWINGS = Set.of("in", "out");
		/** 화면 model/types.ts의 DOOR_TYPES와 같다. */
		static final Set<String> DOOR_TYPES = Set.of("swing", "double", "sliding", "folding", "open");

		Opening {
			require(type != null && TYPES.contains(type), "문과 창 종류");
			require(wall != null && WALLS.contains(wall), "벽 방향");
			requirePosition(offset);
			requireLength(width);
			require(hinge == null || HINGES.contains(hinge), "문 경첩 쪽");
			require(swing == null || SWINGS.contains(swing), "문 열리는 쪽");
			require(doorType == null || DOOR_TYPES.contains(doorType), "문 종류");
		}
	}

	record Furniture(String id, Integer number, String kind, String name, String status, Double width, Double depth,
		Double height, Double x, Double z, Integer rotation, String tone) {

		private static final Set<String> KINDS = FurnitureKinds.ALL;
		private static final Set<String> STATUSES = Set.of("OWNED", "PLANNED", "DISPOSAL");
		private static final Set<Integer> ROTATIONS = Set.of(0, 90, 180, 270);
		/** 사진으로 넣은 가구의 실물 색 단계. furniturescan의 FurnitureSpec.TONES와 같아야 한다(테스트로 확인). */
		static final Set<String> TONES = Set.of("white", "ivory", "beige", "lightwood", "wood", "darkwood", "gray",
			"charcoal", "black", "green", "blue", "pink");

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
			require(tone == null || TONES.contains(tone), "가구 색");
		}
	}

	private static void requireItems(List<?> items, int max, String field) {
		require(items != null && items.size() <= max && items.stream().noneMatch(Objects::isNull), field);
	}

	/** ID가 겹치면 서버는 첫 항목만, 화면은 모두 바꿔 서로 달라진다. */
	private static <T> void requireUnique(List<T> items, Function<T, String> id) {
		require(new HashSet<>(items.stream().map(id).toList()).size() == items.size(), "ID");
	}

	private static void requireId(String id) {
		require(isId(id), "ID");
	}

	private static boolean isId(String id) {
		return id != null && id.matches("[0-9A-Za-z-]{1,64}");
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
