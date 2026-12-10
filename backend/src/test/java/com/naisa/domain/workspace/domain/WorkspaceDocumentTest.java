package com.naisa.domain.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class WorkspaceDocumentTest {

	private static final JsonMapper MAPPER = JsonMapper.shared();

	/** Frontend의 operations.test.ts도 같은 파일을 읽는다. */
	@TestFactory
	Stream<DynamicTest> appliesOperationsLikeFrontend() throws Exception {
		JsonNode cases = MAPPER.readTree(getClass().getResourceAsStream("/workspace-operations.json"));
		return cases.valueStream().map(example -> DynamicTest.dynamicTest(example.get("name").stringValue(), () -> {
			WorkspaceDocument document = WorkspaceDocument.parse(example.get("pages").toString());
			document.apply(operations(example.get("operations").toString()));
			assertThat(MAPPER.readTree(document.toJson())).isEqualTo(example.get("expected"));
		}));
	}

	@Test
	void newDocumentHasOnePage() {
		assertThat(WorkspaceDocument.create().pages()).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"{\"wallpaper\":\"neon\"}",
		"{\"name\":\" \"}",
		"{\"name\":123}",
		"{\"unknown\":true}",
		"{\"id\":\"other\"}",
		"{\"rooms\":[]}",
		"{\"floorPlan\":{\"imageId\":\"i\",\"width\":-1,\"depth\":10}}",
		"{\"wallpaper\":null}"
	})
	void rejectsValuesThatWouldBreakOtherScreens(String value) {
		WorkspaceDocument document = WorkspaceDocument.create();
		String pageId = document.pages().get(0).get("id").stringValue();

		assertThatThrownBy(() -> document.apply(operations(
			"[{\"type\":\"set\",\"target\":\"page\",\"pageId\":\"%s\",\"value\":%s}]".formatted(pageId, value))))
			.isInstanceOf(InvalidEditException.class);
	}

	private static List<EditOperation> operations(String json) {
		return MAPPER.readValue(json, new TypeReference<>() {
		});
	}
}
