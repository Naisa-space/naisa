package com.naisa.domain.floorplanscan.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 평면도에서 읽은 구조. AI는 그림을 그리지 않고 방 직사각형·문·창·기준선만 고른다.
 * 좌표는 이미지 기준 0~1000 정수(x는 왼쪽→오른쪽, y는 위→아래, 벽 중심선)다. mm 변환과 벽 두께 맞춤은 화면이 한다.
 *
 * <p>검사는 두 단계다. 모양(필드·타입)이 틀리면 {@link InvalidLayoutException}으로 다시 묻는다.
 * 값만 조금 벗어난 것(범위 밖 좌표, 뒤집힌 구간, 너무 긴 이름)은 다시 묻지 않고 고쳐 쓰거나 그 항목만 버린다.
 * 다시 물으면 이미지 토큰을 또 쓰는데, 사용자가 어차피 결과를 보고 고칠 수 있기 때문이다.
 *
 * @param plan  평면도가 아니면 false. 이때 rooms는 비어 있다.
 * @param scale 실제 길이를 아는 선분. 화면의 "기준 길이" 단계에 그대로 보여 고칠 수 있게 한다.
 */
public record PlanLayout(boolean plan, Scale scale, List<Room> rooms) {

	public static final int GRID = 1000;
	public static final int MAX_ROOMS = 20;
	public static final int MAX_OPENINGS = 10;
	public static final int MAX_NAME = 10;
	public static final int MIN_MM = 300;
	public static final int MAX_MM = 50_000;
	/** 0~1000 좌표에서 이보다 좁은 방·문·창은 잡음으로 본다. */
	private static final int MIN_SPAN = 5;
	public static final List<String> TYPES = List.of("door", "window");
	public static final List<String> WALLS = List.of("north", "east", "south", "west");
	public static final List<String> HINGES = List.of("start", "end");
	public static final List<String> SWINGS = List.of("in", "out");
	/** 문 종류. 첫 값(여닫이)이 기본이다. 화면 DOOR_TYPES와 같다. */
	public static final List<String> DOORS = List.of("swing", "double", "sliding", "folding", "open");
	/** 한 공간을 나눈 사각형 묶음 번호의 최댓값. 0은 묶음 없음이다. */
	public static final int MAX_SPACE = 20;

	private static final Set<String> FIELDS = Set.of("plan", "scale", "rooms");
	private static final Set<String> SCALE_FIELDS = Set.of("x1", "y1", "x2", "y2", "mm");
	private static final Set<String> ROOM_FIELDS = Set.of("name", "x", "y", "w", "h", "space", "openings");
	private static final Set<String> OPENING_FIELDS = Set.of("type", "wall", "from", "to", "hinge", "swing", "door");

	public record Scale(int x1, int y1, int x2, int y2, int mm) {
	}

	/**
	 * @param space ㄱ자·트인 거실처럼 한 공간을 나눈 사각형끼리 같은 1 이상의 번호. 나누지 않은 방은 0이다.
	 *              화면은 같은 번호끼리 맞닿은 경계에 벽을 세우지 않는다.
	 */
	public record Room(String name, int x, int y, int w, int h, int space, List<Opening> openings) {
	}

	/**
	 * from·to는 벽을 따라 잰 0~1000 좌표다. 위·아래 벽은 x, 왼쪽·오른쪽 벽은 y.
	 * hinge는 경첩이 from 쪽(start)인지 to 쪽(end)인지, swing은 이 방 안(in)으로 열리는지 밖(out)으로 열리는지다.
	 * door는 문 종류(여닫이 swing·양여닫이 double·미닫이 sliding·접이문 folding·문 없는 출입구 open)다.
	 */
	public record Opening(String type, String wall, int from, int to, String hinge, String swing, String door) {
	}

	/**
	 * @throws InvalidLayoutException 모양이 틀리면. 호출한 쪽이 다시 묻는다.
	 */
	public static PlanLayout read(JsonNode node) {
		object(node, FIELDS, "layout");
		JsonNode plan = node.get("plan");
		if (plan == null || !plan.isBoolean()) throw new InvalidLayoutException("plan");
		Scale scale = scale(node.get("scale"));
		JsonNode rooms = node.get("rooms");
		if (rooms == null || !rooms.isArray()) throw new InvalidLayoutException("rooms");
		List<Room> read = new ArrayList<>();
		for (JsonNode room : rooms) {
			Room value = room(room);
			if (value != null && read.size() < MAX_ROOMS) read.add(value);
		}
		// 평면도인데 방을 못 찾았으면 빈 목록으로 넘겨 사용자가 확인 단계에서 직접 그리게 한다.
		return new PlanLayout(plan.booleanValue(), scale, plan.booleanValue() ? List.copyOf(read) : List.of());
	}

	private static Scale scale(JsonNode node) {
		object(node, SCALE_FIELDS, "scale");
		int x1 = coordinate(node, "x1");
		int y1 = coordinate(node, "y1");
		int x2 = coordinate(node, "x2");
		int y2 = coordinate(node, "y2");
		int mm = Math.clamp(integer(node, "mm"), MIN_MM, MAX_MM);
		// 길이가 0인 선은 화면이 축척을 구할 수 없다. 이미지 가로 전체로 바꾸고 화면이 기준 길이 확인을 권한다.
		if (x1 == x2 && y1 == y2) return new Scale(0, y1, GRID, y1, mm);
		return new Scale(x1, y1, x2, y2, mm);
	}

	/** 쓸 수 없는 방(너무 작음)은 null. */
	private static Room room(JsonNode node) {
		object(node, ROOM_FIELDS, "room");
		JsonNode name = node.get("name");
		if (name == null || !name.isString()) throw new InvalidLayoutException("room.name");
		int x = coordinate(node, "x");
		int y = coordinate(node, "y");
		int w = Math.min(integer(node, "w"), GRID - x);
		int h = Math.min(integer(node, "h"), GRID - y);
		JsonNode openings = node.get("openings");
		if (openings == null || !openings.isArray()) throw new InvalidLayoutException("room.openings");
		List<Opening> read = new ArrayList<>();
		for (JsonNode opening : openings) {
			Opening value = opening(opening);
			if (value != null && read.size() < MAX_OPENINGS) read.add(value);
		}
		if (w < MIN_SPAN || h < MIN_SPAN) return null;
		// 묶음 번호는 다시 묻지 않는다. 없거나 틀리면 나누지 않은 방으로 본다.
		JsonNode space = node.get("space");
		int group = space != null && space.isNumber() ? Math.clamp(Math.round(space.doubleValue()), 0, MAX_SPACE) : 0;
		return new Room(name(name.stringValue()), x, y, w, h, group, List.copyOf(read));
	}

	private static Opening opening(JsonNode node) {
		object(node, OPENING_FIELDS, "opening");
		String type = choice(node, "type", TYPES);
		String wall = choice(node, "wall", WALLS);
		int from = coordinate(node, "from");
		int to = coordinate(node, "to");
		if (Math.abs(to - from) < MIN_SPAN) return null;
		// 방향은 다시 묻지 않는다. 없거나 틀리면 지금까지처럼 시작 쪽·안쪽으로 보고 사용자가 고친다.
		String hinge = optionalChoice(node, "hinge", HINGES);
		String swing = optionalChoice(node, "swing", SWINGS);
		String door = optionalChoice(node, "door", DOORS);
		// 구간을 뒤집어 쓰면 경첩도 반대 끝이 된다.
		if (from > to) hinge = hinge.equals("start") ? "end" : "start";
		return new Opening(type, wall, Math.min(from, to), Math.max(from, to), hinge, swing, door);
	}

	/** 줄바꿈·제어 문자를 빼고 앞뒤 공백을 지운다. 비면 "방"이다. */
	private static String name(String raw) {
		String cleaned = raw.replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s+", " ");
		if (cleaned.isEmpty()) return "방";
		return cleaned.codePointCount(0, cleaned.length()) <= MAX_NAME
			? cleaned
			: cleaned.substring(0, cleaned.offsetByCodePoints(0, MAX_NAME));
	}

	public ObjectNode toJson(ObjectMapper mapper) {
		ObjectNode root = mapper.createObjectNode().put("plan", plan);
		root.putObject("scale").put("x1", scale.x1()).put("y1", scale.y1()).put("x2", scale.x2())
			.put("y2", scale.y2()).put("mm", scale.mm());
		ArrayNode rooms = root.putArray("rooms");
		for (Room room : this.rooms) {
			ObjectNode item = rooms.addObject().put("name", room.name()).put("x", room.x()).put("y", room.y())
				.put("w", room.w()).put("h", room.h()).put("space", room.space());
			ArrayNode openings = item.putArray("openings");
			for (Opening opening : room.openings()) {
				openings.addObject().put("type", opening.type()).put("wall", opening.wall())
					.put("from", opening.from()).put("to", opening.to())
					.put("hinge", opening.hinge()).put("swing", opening.swing()).put("door", opening.door());
			}
		}
		return root;
	}

	/**
	 * Responses API {@code text.format}에 넣는 strict JSON 스키마. 설명 문장 없이 정수·enum·짧은 이름만 받아 출력 토큰이 작다.
	 */
	public static ObjectNode schema(ObjectMapper mapper) {
		ObjectNode format = mapper.createObjectNode()
			.put("type", "json_schema")
			.put("name", "floor_plan_layout")
			.put("strict", true);
		ObjectNode schema = format.putObject("schema");
		ObjectNode properties = strictObject(schema, List.of("plan", "scale", "rooms"));
		properties.putObject("plan").put("type", "boolean");
		ObjectNode scale = strictObject(properties.putObject("scale"), List.of("x1", "y1", "x2", "y2", "mm"));
		List.of("x1", "y1", "x2", "y2", "mm").forEach(field -> scale.putObject(field).put("type", "integer"));
		ObjectNode room = strictObject(properties.putObject("rooms").put("type", "array").putObject("items"),
			List.of("name", "x", "y", "w", "h", "space", "openings"));
		room.putObject("name").put("type", "string");
		List.of("x", "y", "w", "h", "space").forEach(field -> room.putObject(field).put("type", "integer"));
		ObjectNode opening = strictObject(room.putObject("openings").put("type", "array").putObject("items"),
			List.of("type", "wall", "from", "to", "hinge", "swing", "door"));
		enumeration(opening.putObject("type"), TYPES);
		enumeration(opening.putObject("wall"), WALLS);
		opening.putObject("from").put("type", "integer");
		opening.putObject("to").put("type", "integer");
		enumeration(opening.putObject("hinge"), HINGES);
		enumeration(opening.putObject("swing"), SWINGS);
		enumeration(opening.putObject("door"), DOORS);
		return format;
	}

	/** properties 노드를 돌려준다. 필드를 넣는 순서가 곧 모델이 쓰는 순서다. */
	private static ObjectNode strictObject(ObjectNode node, List<String> required) {
		node.put("type", "object").put("additionalProperties", false);
		ArrayNode array = node.putArray("required");
		required.forEach(array::add);
		return node.putObject("properties");
	}

	private static void enumeration(ObjectNode property, List<String> values) {
		property.put("type", "string");
		ArrayNode array = property.putArray("enum");
		values.forEach(array::add);
	}

	private static void object(JsonNode node, Set<String> fields, String name) {
		if (node == null || !node.isObject()) throw new InvalidLayoutException(name);
		for (String field : node.propertyNames()) {
			if (!fields.contains(field)) throw new InvalidLayoutException(name + "." + field);
		}
	}

	private static String choice(JsonNode node, String field, List<String> values) {
		JsonNode value = node.get(field);
		if (value == null || !value.isString() || !values.contains(value.stringValue())) {
			throw new InvalidLayoutException(field);
		}
		return value.stringValue();
	}

	/** 없거나 목록에 없으면 첫 값 */
	private static String optionalChoice(JsonNode node, String field, List<String> values) {
		JsonNode value = node.get(field);
		return value != null && value.isString() && values.contains(value.stringValue())
			? value.stringValue()
			: values.getFirst();
	}

	/** 0~1000 밖이면 가장자리로 맞춘다. */
	private static int coordinate(JsonNode node, String field) {
		return Math.clamp(integer(node, field), 0, GRID);
	}

	/** 300, 300.0처럼 정수인 수만 받는다. 소수는 반올림한다. */
	private static int integer(JsonNode node, String field) {
		JsonNode value = node.get(field);
		if (value == null || !value.isNumber()) throw new InvalidLayoutException(field);
		double number = value.doubleValue();
		if (!Double.isFinite(number)) throw new InvalidLayoutException(field);
		return (int) Math.clamp(Math.round(number), Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2);
	}

	/** AI가 형식에 맞지 않게 답했다. */
	public static class InvalidLayoutException extends RuntimeException {
		public InvalidLayoutException(String field) {
			super("평면도 구조 형식이 올바르지 않습니다: " + field);
		}
	}
}
