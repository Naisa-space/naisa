package com.naisa.domain.floorplanscan.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.floorplanscan.domain.PlanLayout.InvalidLayoutException;

class PlanLayoutTest {

	private final ObjectMapper mapper = new ObjectMapper();

	private JsonNode json(String text) {
		return mapper.readTree(text);
	}

	@Test
	void readsRoomsOpeningsAndScale() {
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":100,"y1":200,"x2":150,"y2":200,"mm":900},
			 "rooms":[{"name":"거실","x":300,"y":300,"w":250,"h":400,
			   "openings":[{"type":"window","wall":"south","from":320,"to":520}]}]}
			"""));

		assertThat(layout.plan()).isTrue();
		assertThat(layout.scale()).isEqualTo(new PlanLayout.Scale(100, 200, 150, 200, 900));
		assertThat(layout.rooms()).singleElement().satisfies(room -> {
			assertThat(room.name()).isEqualTo("거실");
			assertThat(room.openings()).containsExactly(
				new PlanLayout.Opening("window", "south", 320, 520, "start", "in", "swing"));
		});
		// 저장했다 다시 읽어도 같다.
		assertThat(PlanLayout.read(layout.toJson(mapper))).isEqualTo(layout);
	}

	@Test
	void fixesSmallMistakesInsteadOfAskingAgain() {
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":10,"y1":10,"x2":10,"y2":10,"mm":5},
			 "rooms":[
			   {"name":"  아주 긴 이름의 방입니다 정말로\\n","x":-20,"y":950,"w":300.4,"h":200,
			    "openings":[{"type":"door","wall":"north","from":90,"to":10},
			                {"type":"door","wall":"east","from":40,"to":42}]},
			   {"name":"점","x":500,"y":500,"w":2,"h":2,"openings":[]}]}
			"""));

		PlanLayout.Room room = layout.rooms().getFirst();
		assertThat(room.name()).hasSize(PlanLayout.MAX_NAME).doesNotContain("\n");
		// 이미지 밖은 가장자리로 자른다.
		assertThat(room.x()).isZero();
		assertThat(room.y() + room.h()).isEqualTo(PlanLayout.GRID);
		assertThat(room.w()).isEqualTo(300);
		// 뒤집힌 구간은 바로 세우고(경첩도 반대 끝), 너무 좁은 문은 버린다.
		assertThat(room.openings()).containsExactly(new PlanLayout.Opening("door", "north", 10, 90, "end", "in", "swing"));
		// 점 같은 방은 버린다.
		assertThat(layout.rooms()).hasSize(1);
		// 길이가 0인 기준선은 가로 전체로, 길이는 최소값으로 맞춘다.
		assertThat(layout.scale()).isEqualTo(new PlanLayout.Scale(0, 10, 1000, 10, PlanLayout.MIN_MM));
	}

	@Test
	void readsDoorDirectionAndDefaultsWhatIsWrong() {
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":0,"y1":0,"x2":100,"y2":0,"mm":900},
			 "rooms":[{"name":"방","x":100,"y":100,"w":300,"h":300,
			   "openings":[{"type":"door","wall":"west","from":150,"to":250,"hinge":"end","swing":"out"},
			               {"type":"door","wall":"east","from":150,"to":250,"hinge":"middle","swing":"up"}]}]}
			"""));

		assertThat(layout.rooms().getFirst().openings()).containsExactly(
			new PlanLayout.Opening("door", "west", 150, 250, "end", "out", "swing"),
			new PlanLayout.Opening("door", "east", 150, 250, "start", "in", "swing"));
	}

	@Test
	void readsSplitSpacesAndDoorKinds() {
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":0,"y1":0,"x2":100,"y2":0,"mm":900},
			 "rooms":[{"name":"거실","x":100,"y":100,"w":300,"h":300,"space":1,
			   "openings":[{"type":"door","wall":"south","from":150,"to":250,"hinge":"end","swing":"in",
			                "door":"sliding"},
			               {"type":"door","wall":"west","from":150,"to":250,"door":"revolving"}]},
			          {"name":"주방","x":400,"y":100,"w":200,"h":200,"space":99,"openings":[]},
			          {"name":"방","x":100,"y":400,"w":200,"h":200,"openings":[]}]}
			"""));

		assertThat(layout.rooms()).extracting(PlanLayout.Room::space).containsExactly(1, PlanLayout.MAX_SPACE, 0);
		// 모르는 문 종류는 다시 묻지 않고 여닫이로 본다.
		assertThat(layout.rooms().getFirst().openings()).containsExactly(
			new PlanLayout.Opening("door", "south", 150, 250, "end", "in", "sliding"),
			new PlanLayout.Opening("door", "west", 150, 250, "start", "in", "swing"));
		assertThat(PlanLayout.read(layout.toJson(mapper))).isEqualTo(layout);
	}

	@Test
	void notAPlanHasNoRooms() {
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":false,"scale":{"x1":0,"y1":500,"x2":1000,"y2":500,"mm":10000},"rooms":[]}
			"""));
		assertThat(layout.plan()).isFalse();
		assertThat(layout.rooms()).isEmpty();
	}

	@Test
	void planWithoutRoomsIsLeftToDraw() {
		// 평면도인데 방을 못 찾았으면 실패가 아니라 빈 결과로 넘긴다. 사용자가 확인 단계에서 직접 그린다.
		PlanLayout layout = PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":0,"y1":0,"x2":10,"y2":0,"mm":900},"rooms":[]}
			"""));
		assertThat(layout.plan()).isTrue();
		assertThat(layout.rooms()).isEmpty();
	}

	@Test
	void wrongShapesAreAskedAgain() {
		assertThatThrownBy(() -> PlanLayout.read(null)).isInstanceOf(InvalidLayoutException.class);
		assertThatThrownBy(() -> PlanLayout.read(json("{\"plan\":true}"))).isInstanceOf(InvalidLayoutException.class);
		// 모르는 문·창 종류
		assertThatThrownBy(() -> PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":0,"y1":0,"x2":10,"y2":0,"mm":900},
			 "rooms":[{"name":"방","x":0,"y":0,"w":100,"h":100,
			   "openings":[{"type":"arch","wall":"north","from":0,"to":50}]}]}
			"""))).isInstanceOf(InvalidLayoutException.class);
		// 모르는 필드
		assertThatThrownBy(() -> PlanLayout.read(json("""
			{"plan":true,"scale":{"x1":0,"y1":0,"x2":10,"y2":0,"mm":900},"rooms":[],"note":"hi"}
			"""))).isInstanceOf(InvalidLayoutException.class);
	}

	@Test
	void schemaIsStrictAtEveryLevel() {
		JsonNode format = PlanLayout.schema(mapper);
		assertThat(format.get("strict").asBoolean()).isTrue();
		JsonNode schema = format.get("schema");
		JsonNode room = schema.at("/properties/rooms/items");
		JsonNode opening = room.at("/properties/openings/items");
		for (JsonNode object : new JsonNode[] {schema, schema.at("/properties/scale"), room, opening}) {
			assertThat(object.get("additionalProperties").asBoolean()).isFalse();
			assertThat(object.get("required").size()).isEqualTo(object.get("properties").size());
		}
	}
}
