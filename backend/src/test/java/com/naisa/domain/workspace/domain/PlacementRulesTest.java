package com.naisa.domain.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PlacementRulesTest {

	private static final JsonMapper MAPPER = JsonMapper.shared();

	/** Frontend의 geometry.test.ts도 같은 파일을 읽는다. */
	@TestFactory
	Stream<DynamicTest> findsIssuesLikeFrontend() throws Exception {
		JsonNode cases = MAPPER.readTree(getClass().getResourceAsStream("/placement-issues.json"));
		return cases.valueStream().map(example -> DynamicTest.dynamicTest(example.get("name").stringValue(), () -> {
			JsonNode page = example.get("page");

			Map<String, List<String>> issues = new LinkedHashMap<>();
			PlacementRules.findIssues(page).forEach((id, found) ->
				issues.put(id, found.stream().map(PlacementRules.Issue::message).toList()));
			Map<String, List<String>> expectedIssues = new LinkedHashMap<>();
			example.get("issues").properties().forEach(entry -> expectedIssues.put(entry.getKey(),
				entry.getValue().valueStream().map(JsonNode::stringValue).toList()));
			assertThat(issues).isEqualTo(expectedIssues);

			for (JsonNode item : page.get("furniture")) {
				JsonNode expectedRoom = example.get("roomOf").get(item.get("id").stringValue());
				assertThat(PlacementRules.findRoomId(item, page).orElse(null))
					.as("%s의 방", item.get("id").stringValue())
					.isEqualTo(expectedRoom.isNull() ? null : expectedRoom.stringValue());
			}
		}));
	}
}
