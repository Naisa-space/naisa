package com.naisa.domain.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
	private static final String ROOM = "{\"id\":\"room-1\",\"name\":\"거실\",\"width\":4000,\"depth\":3000,"
		+ "\"height\":2300,\"x\":0,\"z\":0,\"openings\":[]}";
	/** 뒤에 회전 값과 닫는 괄호를 붙여 쓴다. */
	private static final String BOX = "{\"id\":\"box-1\",\"number\":1,\"kind\":\"box\",\"name\":\"상자\","
		+ "\"status\":\"OWNED\",\"width\":300,\"depth\":300,\"height\":300,\"x\":0,\"z\":0,\"rotation\":";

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
		"{\"wallpaper\":null}",
		"{\"north\":360}",
		"{\"north\":-1}",
		"{\"north\":\"south\"}",
		"{\"note\":123}"
	})
	void rejectsValuesThatWouldBreakOtherScreens(String value) {
		WorkspaceDocument document = WorkspaceDocument.create();
		String pageId = document.pages().get(0).get("id").stringValue();

		assertThatThrownBy(() -> document.apply(operations(
			"[{\"type\":\"set\",\"target\":\"page\",\"pageId\":\"%s\",\"value\":%s}]".formatted(pageId, value))))
			.isInstanceOf(InvalidEditException.class);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"\"rooms\":[null],\"furniture\":[]",
		"\"rooms\":[],\"furniture\":[null]",
		"\"rooms\":[" + ROOM + "," + ROOM + "],\"furniture\":[]",
		"\"rooms\":[],\"furniture\":[" + BOX + "90}," + BOX + "90}]",
		"\"rooms\":[],\"furniture\":[" + BOX + "90.5}]",
		"\"rooms\":[],\"furniture\":[" + BOX + "90,\"tone\":\"neon\"}]"
	})
	void rejectsPagesWithBrokenLists(String lists) {
		assertThatThrownBy(() -> WorkspaceDocument.create().apply(insertPage(lists)))
			.isInstanceOf(InvalidEditException.class);
	}

	@Test
	void acceptsPageWithRoomAndFurniture() {
		WorkspaceDocument document = WorkspaceDocument.create();

		document.apply(insertPage("\"rooms\":[" + ROOM + "],\"furniture\":[" + BOX + "90}]"));

		assertThat(document.pages()).hasSize(2);
	}

	@Test
	void keepsThePageNoteOfAnAiSuggestionAndRejectsAnOverlongOne() {
		WorkspaceDocument document = WorkspaceDocument.create();
		document.apply(insertPage("\"rooms\":[" + ROOM + "],\"furniture\":[],\"note\":\"AI 추천: 침대 머리를 벽에\""));

		JsonNode inserted = document.pages().valueStream().filter(page -> page.get("id").stringValue().equals("new"))
			.findFirst().orElseThrow();
		assertThat(inserted.get("note").stringValue()).isEqualTo("AI 추천: 침대 머리를 벽에");
		assertThatThrownBy(() -> WorkspaceDocument.create().apply(insertPage(
			"\"rooms\":[],\"furniture\":[],\"note\":\"" + "가".repeat(PageContent.NOTE_MAX + 1) + "\"")))
			.isInstanceOf(InvalidEditException.class);
	}

	@Test
	void acceptsRoomWithOutlets() {
		String room = ROOM.replace("\"openings\":[]", "\"openings\":[],\"outlets\":[{\"wall\":\"north\",\"offset\":500}]");

		WorkspaceDocument document = WorkspaceDocument.create();
		document.apply(insertPage("\"rooms\":[" + room + "],\"furniture\":[]"));

		JsonNode inserted = document.pages().valueStream().filter(page -> page.get("id").stringValue().equals("new"))
			.findFirst().orElseThrow();
		assertThat(inserted.get("rooms").get(0).get("outlets")).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"[{\"wall\":\"up\",\"offset\":500}]",
		"[{\"wall\":\"north\"}]",
		"[null]",
		"[{\"wall\":\"north\",\"offset\":500,\"kind\":\"usb\"}]"
	})
	void rejectsBrokenOutlets(String outlets) {
		String room = ROOM.replace("\"openings\":[]", "\"openings\":[],\"outlets\":" + outlets);

		assertThatThrownBy(() -> WorkspaceDocument.create().apply(insertPage("\"rooms\":[" + room + "],\"furniture\":[]")))
			.isInstanceOf(InvalidEditException.class);
	}

	@Test
	void keepsTheNorthDirectionOfAPage() {
		WorkspaceDocument document = WorkspaceDocument.create();
		String pageId = document.pages().get(0).get("id").stringValue();

		document.apply(operations(
			"[{\"type\":\"set\",\"target\":\"page\",\"pageId\":\"%s\",\"value\":{\"north\":135}}]".formatted(pageId)));

		assertThat(document.pages().get(0).get("north").doubleValue()).isEqualTo(135);
	}

	@Test
	void keepsTheRealColorOfFurnitureAddedFromAPhoto() {
		WorkspaceDocument document = WorkspaceDocument.create();

		document.apply(insertPage("\"rooms\":[],\"furniture\":[" + BOX + "90,\"tone\":\"darkwood\"}]"));

		JsonNode furniture = document.pages().valueStream()
			.filter(page -> page.get("id").stringValue().equals("new"))
			.findFirst().orElseThrow().get("furniture").get(0);
		assertThat(furniture.get("tone").stringValue()).isEqualTo("darkwood");
	}

	@Test
	void furnitureColorsMatchWhatThePhotoScanCanAnswer() {
		assertThat(PageContent.Furniture.TONES)
			.containsExactlyInAnyOrderElementsOf(com.naisa.domain.furniturescan.domain.FurnitureSpec.TONES);
	}

	@Test
	void rejectsPageTooLargeToSendInOneMessage() {
		String opening = "{\"type\":\"window\",\"wall\":\"north\",\"offset\":1234.5,\"width\":1000}";
		String openings = String.join(",", Collections.nCopies(50, opening));
		String rooms = IntStream.range(0, 100)
			.mapToObj(index -> ROOM.replace("room-1", "room-" + index).replace("[]", "[" + openings + "]"))
			.collect(Collectors.joining(","));

		assertThatThrownBy(() -> WorkspaceDocument.create()
			.apply(insertPage("\"rooms\":[" + rooms + "],\"furniture\":[]")))
			.isInstanceOf(InvalidEditException.class)
			.hasMessageContaining("담을 수 있는 양");
	}

	private static List<EditOperation> insertPage(String lists) {
		return operations(("[{\"type\":\"insert\",\"target\":\"page\",\"pageId\":\"new\",\"value\":"
			+ "{\"id\":\"new\",\"name\":\"새 페이지\",\"wallpaper\":\"ivory\",%s}}]").formatted(lists));
	}

	private static List<EditOperation> operations(String json) {
		return MAPPER.readValue(json, new TypeReference<>() {
		});
	}
}
