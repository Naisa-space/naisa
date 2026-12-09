package com.naisa.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ApiResponseTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void successResponseContainsDataAndOmitsError() throws Exception {
		JsonNode response = jsonMapper.readTree(jsonMapper.writeValueAsString(ApiResponse.ok(Map.of("id", 1))));

		assertThat(response.get("success").booleanValue()).isTrue();
		assertThat(response.at("/data/id").intValue()).isEqualTo(1);
		assertThat(response.has("error")).isFalse();
	}

	@Test
	void failureResponseContainsErrorAndOmitsData() throws Exception {
		JsonNode response = jsonMapper.readTree(
			jsonMapper.writeValueAsString(ApiResponse.fail("COMMON_400", "잘못된 요청입니다.")));

		assertThat(response.get("success").booleanValue()).isFalse();
		assertThat(response.at("/error/code").textValue()).isEqualTo("COMMON_400");
		assertThat(response.at("/error/message").textValue()).isEqualTo("잘못된 요청입니다.");
		assertThat(response.has("data")).isFalse();
	}
}
