package com.naisa.domain.furniturescan.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.furniturescan.domain.FurnitureSpec.InvalidSpecException;

class FurnitureSpecTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();
	private static final String SOFA = """
		{"furniture":true,"kind":"sofa","width":2100,"depth":900.0,"height":850,"tone":"gray","confidence":"high"}
		""";

	@Test
	void readsAnAnswerAndWritesItBackWithIntegers() {
		FurnitureSpec spec = FurnitureSpec.read(MAPPER.readTree(SOFA));

		assertThat(spec).isEqualTo(new FurnitureSpec(true, "sofa", 2100, 900, 850, "gray", "high"));
		assertThat(spec.toJson(MAPPER).get("depth").isInt()).isTrue();
	}

	@Test
	void rejectsAnswersOutsideTheFixedChoices() {
		assertInvalid("kind", "\"spaceship\"");
		assertInvalid("tone", "\"neon\"");
		assertInvalid("confidence", "\"certain\"");
		assertInvalid("width", "12.5");
		assertInvalid("width", "50");
		assertInvalid("height", "3000");
		assertInvalid("depth", "\"900\"");
		assertInvalid("furniture", "\"yes\"");
		ObjectNode extra = (ObjectNode) MAPPER.readTree(SOFA);
		extra.put("style", "modern");
		assertThatThrownBy(() -> FurnitureSpec.read(extra)).isInstanceOf(InvalidSpecException.class);
		ObjectNode missing = (ObjectNode) MAPPER.readTree(SOFA);
		missing.remove("tone");
		assertThatThrownBy(() -> FurnitureSpec.read(missing)).isInstanceOf(InvalidSpecException.class);
		assertThatThrownBy(() -> FurnitureSpec.read(MAPPER.readTree("[]"))).isInstanceOf(InvalidSpecException.class);
	}

	@Test
	void schemaIsStrictWithEveryFieldRequired() {
		JsonNode format = FurnitureSpec.schema(MAPPER);

		assertThat(format.get("type").asString()).isEqualTo("json_schema");
		assertThat(format.get("strict").booleanValue()).isTrue();
		JsonNode schema = format.get("schema");
		assertThat(schema.get("additionalProperties").booleanValue()).isFalse();
		assertThat(schema.get("required").size()).isEqualTo(schema.get("properties").size());
		assertThat(schema.get("properties").get("kind").get("enum").size()).isEqualTo(FurnitureSpec.KINDS.size());
		assertThat(schema.get("properties").get("tone").get("enum").size()).isEqualTo(FurnitureSpec.TONES.size());
	}

	private static void assertInvalid(String field, String value) {
		ObjectNode node = (ObjectNode) MAPPER.readTree(SOFA);
		node.set(field, MAPPER.readTree(value));
		assertThatThrownBy(() -> FurnitureSpec.read(node)).as(field + "=" + value)
			.isInstanceOf(InvalidSpecException.class);
	}
}
