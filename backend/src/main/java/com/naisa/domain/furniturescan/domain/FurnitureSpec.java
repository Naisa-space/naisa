package com.naisa.domain.furniturescan.domain;

import java.util.List;
import java.util.Set;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 사진에서 읽은 가구 사양. AI는 모양을 만들지 않고 이 값만 고른다. 3D는 화면의 파라메트릭 모델이 만들어,
 * 어떤 사진이든 같은 디자인 언어의 가구가 된다.
 *
 * @param furniture 가구 사진이 아니면 false. 이때 나머지 값은 쓰지 않는다.
 * @param kind      화면 카탈로그의 가구 종류
 * @param tone      주된 색을 정해진 색 단계로 고른 것
 * @param confidence high·medium·low. 화면이 low면 확인을 더 권한다.
 */
public record FurnitureSpec(boolean furniture, String kind, int width, int depth, int height, String tone,
	String confidence) {

	/** 화면 카탈로그(frontend catalog.ts), 페이지 검사(PageContent)와 같은 목록 */
	public static final List<String> KINDS = List.of("sofa", "armchair", "bed", "table", "dining", "desk", "chair",
		"wardrobe", "drawer", "nightstand", "vanity", "mirror", "hanger", "shelf", "tv", "fridge", "washer", "aircon",
		"shoerack", "lamp", "plant", "rug", "curtain", "box");
	/** 화면 팔레트(frontend palette.ts FURNITURE_TONES)와 같은 목록 */
	public static final List<String> TONES = List.of("white", "ivory", "beige", "lightwood", "wood", "darkwood",
		"gray", "charcoal", "black", "green", "blue", "pink");
	public static final List<String> CONFIDENCES = List.of("high", "medium", "low");
	public static final int MIN_SIDE = 100;
	public static final int MAX_SIDE = 4_000;
	public static final int MIN_HEIGHT = 5;
	public static final int MAX_HEIGHT = 2_500;

	private static final Set<String> FIELDS = Set.of("furniture", "kind", "width", "depth", "height", "tone",
		"confidence");

	/**
	 * AI 출력을 검사한다. strict 스키마를 써도 공급자나 모델에 따라 지켜지지 않을 수 있어 서버가 다시 본다.
	 *
	 * @throws InvalidSpecException 형식이 틀리면. 호출한 쪽이 다시 시도한다.
	 */
	public static FurnitureSpec read(JsonNode node) {
		if (node == null || !node.isObject()) throw new InvalidSpecException("JSON 객체가 아닙니다.");
		for (String name : node.propertyNames()) {
			if (!FIELDS.contains(name)) throw new InvalidSpecException("모르는 필드: " + name);
		}
		JsonNode furniture = node.get("furniture");
		if (furniture == null || !furniture.isBoolean()) throw new InvalidSpecException("furniture");
		String kind = choice(node, "kind", KINDS);
		String tone = choice(node, "tone", TONES);
		String confidence = choice(node, "confidence", CONFIDENCES);
		int width = length(node, "width", MIN_SIDE, MAX_SIDE);
		int depth = length(node, "depth", MIN_SIDE, MAX_SIDE);
		int height = length(node, "height", MIN_HEIGHT, MAX_HEIGHT);
		return new FurnitureSpec(furniture.booleanValue(), kind, width, depth, height, tone, confidence);
	}

	public ObjectNode toJson(ObjectMapper mapper) {
		return mapper.createObjectNode()
			.put("furniture", furniture)
			.put("kind", kind)
			.put("width", width)
			.put("depth", depth)
			.put("height", height)
			.put("tone", tone)
			.put("confidence", confidence);
	}

	/**
	 * Responses API {@code text.format}에 넣는 strict JSON 스키마. 자유 문장을 받지 않고 enum과 정수만 받아
	 * 출력 토큰이 작고, 같은 사진이면 같은 답이 나오기 쉽다.
	 */
	public static ObjectNode schema(ObjectMapper mapper) {
		ObjectNode format = mapper.createObjectNode()
			.put("type", "json_schema")
			.put("name", "furniture_spec")
			.put("strict", true);
		ObjectNode schema = format.putObject("schema").put("type", "object").put("additionalProperties", false);
		ObjectNode properties = schema.putObject("properties");
		properties.putObject("furniture").put("type", "boolean");
		enumeration(properties.putObject("kind"), KINDS);
		integer(properties.putObject("width"));
		integer(properties.putObject("depth"));
		integer(properties.putObject("height"));
		enumeration(properties.putObject("tone"), TONES);
		enumeration(properties.putObject("confidence"), CONFIDENCES);
		ArrayNode required = schema.putArray("required");
		List.of("furniture", "kind", "width", "depth", "height", "tone", "confidence").forEach(required::add);
		return format;
	}

	private static void enumeration(ObjectNode property, List<String> values) {
		property.put("type", "string");
		ArrayNode array = property.putArray("enum");
		values.forEach(array::add);
	}

	private static void integer(ObjectNode property) {
		// minimum·maximum은 공급자마다 strict 지원이 달라 스키마에 넣지 않고, 범위는 프롬프트와 서버 검사가 지킨다.
		property.put("type", "integer");
	}

	private static String choice(JsonNode node, String field, List<String> values) {
		JsonNode value = node.get(field);
		if (value == null || !value.isString() || !values.contains(value.stringValue())) {
			throw new InvalidSpecException(field);
		}
		return value.stringValue();
	}

	/** 1200, 1200.0처럼 값이 정수면 받는다. 범위를 벗어나면 다시 묻는다. */
	private static int length(JsonNode node, String field, int min, int max) {
		JsonNode value = node.get(field);
		if (value == null || !value.isNumber()) throw new InvalidSpecException(field);
		double number = value.doubleValue();
		if (number != Math.rint(number) || number < min || number > max) throw new InvalidSpecException(field);
		return (int) number;
	}

	/** AI가 형식에 맞지 않게 답했다. */
	public static class InvalidSpecException extends RuntimeException {
		public InvalidSpecException(String field) {
			super("가구 사양 형식이 올바르지 않습니다: " + field);
		}
	}
}
