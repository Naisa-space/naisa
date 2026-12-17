package com.naisa.domain.moving.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.moving.service.MovingInventoryService;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MovingInventoryIntegrationTest {

	/** 거실(0~4000 × 0~3000) 안에 같은 모델 소파 두 개, 방 밖 의자 하나, 구매 예정 가구 하나. 두 번째 페이지는 복제본이다. */
	private static final String PAGES = """
		[{"id":"page-1","name":"집","wallpaper":"ivory","rooms":[
		   {"id":"room-living","name":"거실","width":4000,"depth":3000,"height":2400,"x":0,"z":0,"openings":[]},
		   {"id":"room-bed","name":"침실","width":3000,"depth":3000,"height":2400,"x":5000,"z":0,"openings":[]}],
		  "furniture":[
		   {"id":"sofa-a","number":1,"kind":"sofa","name":"3인 소파","status":"OWNED","width":1800,"depth":800,"height":900,"x":1000,"z":1000,"rotation":0},
		   {"id":"sofa-b","number":2,"kind":"sofa","name":"3인 소파","status":"OWNED","width":1800,"depth":800,"height":900,"x":3000,"z":2000,"rotation":0},
		   {"id":"chair-out","number":3,"kind":"chair","name":"의자","status":"OWNED","width":450.4996,"depth":500,"height":800,"x":20000,"z":20000,"rotation":0},
		   {"id":"desk-plan","number":4,"kind":"desk","name":"새 책상","status":"PLANNED","width":1200,"depth":600,"height":720,"x":6000,"z":1000,"rotation":0}]},
		 {"id":"page-2","name":"집 복사본","wallpaper":"ivory","rooms":[
		   {"id":"room-living","name":"거실","width":4000,"depth":3000,"height":2400,"x":0,"z":0,"openings":[]}],
		  "furniture":[
		   {"id":"sofa-a","number":1,"kind":"sofa","name":"3인 소파","status":"OWNED","width":1800,"depth":800,"height":900,"x":2000,"z":1500,"rotation":90}]}]
		""";

	@Autowired MockMvc mockMvc;
	@Autowired ObjectMapper objectMapper;
	@Autowired ProjectService projectService;
	@Autowired ProjectMemberRepository memberRepository;
	@Autowired AppUserRepository userRepository;
	@Autowired WorkspaceDocumentService documentService;
	@Autowired MovingInventoryService inventoryService;
	@Autowired JdbcTemplate jdbcTemplate;

	private AppUser owner;
	private AppUser editor;
	private AppUser viewer;
	private AppUser outsider;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		editor = completedUser("편집자");
		viewer = completedUser("조회자");
		outsider = completedUser("외부인");
		projectId = createProjectWithLayout(owner);
		memberRepository.insert(projectId, editor.getId(), ProjectRole.EDITOR);
		memberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void emptyInventoryHasZeroVolumeAndUnclassifiedGroup() throws Exception {
		JsonNode inventory = data(perform(get(base()), owner).andExpect(status().isOk()));
		assertThat(inventory.get("editable").asBoolean()).isTrue();
		assertThat(inventory.get("units").get("dimension").asString()).isEqualTo("MM");
		assertThat(inventory.get("units").get("volume").asString()).isEqualTo("M3");
		assertThat(inventory.get("items")).isEmpty();
		assertThat(decimal(inventory.get("summary").get("totalVolumeM3"))).isZero();
		JsonNode rooms = inventory.get("rooms");
		assertThat(rooms).hasSize(3);
		assertThat(rooms.get(0).get("roomName").asString()).isEqualTo("거실");
		assertThat(rooms.get(0).get("available").asBoolean()).isTrue();
		assertThat(rooms.get(2).get("roomKey").asString()).isEqualTo("UNCLASSIFIED");
		assertThat(rooms.get(2).get("roomName").asString()).isEqualTo("미분류");
		assertThat(inventory.get("kinds")).hasSize(3);
	}

	@Test
	void importCountsSameModelSeparatelyAndDuplicatedPlacementOnce() throws Exception {
		JsonNode result = importOwned(owner);
		assertThat(result.get("createdCount").asInt()).isEqualTo(3);
		JsonNode inventory = result.get("inventory");
		JsonNode items = inventory.get("items");
		assertThat(items).hasSize(3);
		assertThat(sourceIds(items)).containsExactly("sofa-a", "sofa-b", "chair-out");
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM moving_item WHERE source_furniture_id = 'sofa-a'", Integer.class)).isEqualTo(1);

		JsonNode sofa = items.get(0);
		assertThat(sofa.get("source").asString()).isEqualTo("OWNED_FURNITURE");
		assertThat(sofa.get("kind").asString()).isEqualTo("FURNITURE");
		assertThat(sofa.get("roomId").asString()).isEqualTo("room-living");
		assertThat(sofa.get("quantity").asInt()).isEqualTo(1);
		// 1800 × 800 × 900 mm = 1.296 m³
		assertThat(decimal(sofa.get("volumeM3"))).isEqualByComparingTo("1.296");

		JsonNode chair = items.get(2);
		assertThat(chair.get("roomKey").asString()).isEqualTo("UNCLASSIFIED");
		assertThat(chair.get("roomName").asString()).isEqualTo("미분류");
		assertThat(chair.get("roomId").isNull()).isTrue();
		// 원본 450.4996mm는 저장 정밀도로 반올림해 450.5mm. 450.5 × 500 × 800 mm = 0.1802 m³
		assertThat(decimal(chair.get("widthMm"))).isEqualByComparingTo("450.5");
		assertThat(decimal(chair.get("volumeM3"))).isEqualByComparingTo("0.1802");

		assertThat(decimal(inventory.get("summary").get("totalVolumeM3"))).isEqualByComparingTo("2.7722");
		JsonNode living = room(inventory, "room-living");
		assertThat(living.get("summary").get("itemCount").asInt()).isEqualTo(2);
		assertThat(decimal(living.get("summary").get("totalVolumeM3"))).isEqualByComparingTo("2.592");
		assertThat(decimal(room(inventory, "UNCLASSIFIED").get("summary").get("totalVolumeM3")))
			.isEqualByComparingTo("0.1802");
		assertThat(room(inventory, "room-bed").get("summary").get("itemCount").asInt()).isZero();
	}

	@Test
	void reimportKeepsEditsExclusionsAndDeletedTombstones() throws Exception {
		JsonNode items = importOwned(owner).get("inventory").get("items");
		long sofaA = items.get(0).get("id").asLong();
		long sofaB = items.get(1).get("id").asLong();
		long chair = items.get(2).get("id").asLong();

		perform(put(item(sofaA)).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"FURNITURE","name":"분해한 소파","roomId":"room-bed","quantity":2,
			 "widthMm":1000,"depthMm":800,"heightMm":500}
			"""), editor).andExpect(status().isOk());
		perform(patch(item(sofaB) + "/inclusion").contentType(MediaType.APPLICATION_JSON)
			.content("{\"included\":false}"), editor).andExpect(status().isOk());
		perform(delete(item(chair)), editor).andExpect(status().isOk());

		JsonNode again = importOwned(editor);
		assertThat(again.get("createdCount").asInt()).isZero();
		JsonNode inventory = again.get("inventory");
		assertThat(sourceIds(inventory.get("items"))).containsExactly("sofa-a", "sofa-b");
		JsonNode edited = inventory.get("items").get(0);
		assertThat(edited.get("name").asString()).isEqualTo("분해한 소파");
		assertThat(edited.get("roomId").asString()).isEqualTo("room-bed");
		assertThat(edited.get("quantity").asInt()).isEqualTo(2);
		assertThat(inventory.get("items").get(1).get("included").asBoolean()).isFalse();
		// 수정한 소파 1000 × 800 × 500 × 2 = 0.8 m³만 포함, 제외한 소파와 삭제한 의자는 빠진다
		JsonNode summary = inventory.get("summary");
		assertThat(decimal(summary.get("totalVolumeM3"))).isEqualByComparingTo("0.8");
		assertThat(summary.get("includedCount").asInt()).isEqualTo(1);
		assertThat(summary.get("excludedCount").asInt()).isEqualTo(1);
		assertThat(summary.get("includedQuantity").asLong()).isEqualTo(2);
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM moving_item WHERE project_id = ?", Integer.class, projectId)).isEqualTo(3);
	}

	@Test
	void concurrentImportsCreateEachSourceOnce() throws Exception {
		int threads = 4;
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		CyclicBarrier barrier = new CyclicBarrier(threads);
		try {
			Callable<Integer> request = () -> {
				barrier.await(10, TimeUnit.SECONDS);
				return inventoryService.importOwnedFurniture(projectId, owner.getId()).createdCount();
			};
			List<Future<Integer>> futures = new ArrayList<>();
			for (int index = 0; index < threads; index++) {
				futures.add(executor.submit(request));
			}
			int created = 0;
			for (Future<Integer> future : futures) {
				created += future.get(20, TimeUnit.SECONDS);
			}
			assertThat(created).isEqualTo(3);
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM moving_item WHERE project_id = ?", Integer.class, projectId)).isEqualTo(3);
	}

	@Test
	void manualItemsWithoutDimensionsStayListedButUnestimated() throws Exception {
		importOwned(owner);
		JsonNode inventory = data(perform(post(base()).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"BOX","name":"  책 박스 ","roomId":"room-bed","quantity":3,
			 "widthMm":400.5,"depthMm":300,"heightMm":250}
			"""), owner).andExpect(status().isOk()));
		JsonNode box = inventory.get("items").get(3);
		assertThat(box.get("source").asString()).isEqualTo("MANUAL");
		assertThat(box.get("name").asString()).isEqualTo("책 박스");
		// 400.5 × 300 × 250 × 3 mm = 0.0901125 m³ (반올림하지 않는다)
		assertThat(box.get("volumeM3").asString()).isEqualTo("0.0901125");

		inventory = data(perform(post(base()).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"OTHER","name":"화분","quantity":2,"widthMm":300}
			"""), owner).andExpect(status().isOk()));
		JsonNode plant = inventory.get("items").get(4);
		assertThat(plant.get("volumeEstimated").asBoolean()).isFalse();
		assertThat(plant.get("volumeM3").isNull()).isTrue();
		assertThat(plant.get("roomKey").asString()).isEqualTo("UNCLASSIFIED");

		JsonNode summary = inventory.get("summary");
		assertThat(summary.get("itemCount").asInt()).isEqualTo(5);
		assertThat(summary.get("unestimatedCount").asInt()).isEqualTo(1);
		assertThat(decimal(summary.get("totalVolumeM3"))).isEqualByComparingTo("2.8623125");
		JsonNode unclassified = room(inventory, "UNCLASSIFIED");
		assertThat(unclassified.get("summary").get("unestimatedCount").asInt()).isEqualTo(1);
		assertThat(kind(unclassified.get("kinds"), "OTHER").get("summary").get("itemCount").asInt()).isEqualTo(1);
		assertThat(decimal(kind(inventory.get("kinds"), "BOX").get("summary").get("totalVolumeM3")))
			.isEqualByComparingTo("0.0901125");

		// 치수를 채우면 미산정이 풀린다
		long plantId = plant.get("id").asLong();
		inventory = data(perform(put(item(plantId)).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"OTHER","name":"화분","quantity":2,"widthMm":300,"depthMm":300,"heightMm":1000}
			"""), owner).andExpect(status().isOk()));
		assertThat(inventory.get("summary").get("unestimatedCount").asInt()).isZero();
		assertThat(decimal(inventory.get("summary").get("totalVolumeM3"))).isEqualByComparingTo("3.0423125");

		// 미산정 품목을 제외하면 미산정 수에서도 빠진다
		perform(put(item(plantId)).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"OTHER","name":"화분","quantity":2}
			"""), owner).andExpect(status().isOk());
		inventory = data(perform(patch(item(plantId) + "/inclusion").contentType(MediaType.APPLICATION_JSON)
			.content("{\"included\":false}"), owner).andExpect(status().isOk()));
		assertThat(inventory.get("summary").get("unestimatedCount").asInt()).isZero();
		assertThat(inventory.get("summary").get("excludedCount").asInt()).isEqualTo(1);
	}

	@Test
	void roomSnapshotIsKeptWhenSourceRoomWasRemoved() throws Exception {
		long sofa = importOwned(owner).get("inventory").get("items").get(0).get("id").asLong();
		jdbcTemplate.update("UPDATE workspace_document SET pages = ? WHERE project_id = ?",
			PAGES.replace("\"id\":\"room-living\"", "\"id\":\"room-gone\""), projectId);

		JsonNode inventory = data(perform(put(item(sofa)).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"FURNITURE","name":"소파","roomId":"room-living","quantity":1}
			"""), owner).andExpect(status().isOk()));
		JsonNode living = room(inventory, "room-living");
		assertThat(living.get("available").asBoolean()).isFalse();
		assertThat(living.get("summary").get("itemCount").asInt()).isEqualTo(2);

		perform(put(item(sofa)).contentType(MediaType.APPLICATION_JSON).content("""
			{"kind":"FURNITURE","name":"소파","roomId":"room-unknown","quantity":1}
			"""), owner).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MOVING_ROOM_404"));
	}

	@Test
	void invalidInputIsRejected() throws Exception {
		long sofa = importOwned(owner).get("inventory").get("items").get(0).get("id").asLong();
		List<String> invalidCreates = List.of(
			"{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":0}",
			"{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":10000}",
			"{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1,\"widthMm\":-1}",
			"{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1,\"heightMm\":0}",
			"{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1,\"depthMm\":1.0001}",
			"{\"kind\":\"BOX\",\"name\":\"   \",\"quantity\":1}",
			"{\"kind\":\"FURNITURE\",\"name\":\"가구\",\"quantity\":1}",
			"{\"kind\":\"CAR\",\"name\":\"차\",\"quantity\":1}");
		for (String body : invalidCreates) {
			perform(post(base()).contentType(MediaType.APPLICATION_JSON).content(body), owner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("COMMON_400"));
		}
		perform(put(item(sofa)).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"BOX\",\"name\":\"소파\",\"quantity\":1}"), owner)
			.andExpect(status().isBadRequest());
		perform(post(base()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"BOX\",\"name\":\"박스\",\"roomId\":\"room-unknown\",\"quantity\":1}"), owner)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MOVING_ROOM_404"));
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM moving_item WHERE project_id = ?", Integer.class, projectId)).isEqualTo(3);
	}

	@Test
	void viewerReadsOnlyAndOutsiderIsBlocked() throws Exception {
		long sofa = importOwned(owner).get("inventory").get("items").get(0).get("id").asLong();
		JsonNode inventory = data(perform(get(base()), viewer).andExpect(status().isOk()));
		assertThat(inventory.get("editable").asBoolean()).isFalse();
		assertThat(inventory.get("items")).hasSize(3);

		perform(post(base() + "/imports"), viewer).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PROJECT_403"));
		perform(patch(item(sofa) + "/inclusion").contentType(MediaType.APPLICATION_JSON)
			.content("{\"included\":false}"), viewer).andExpect(status().isForbidden());
		perform(delete(item(sofa)), viewer).andExpect(status().isForbidden());
		perform(post(base()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1}"), viewer)
			.andExpect(status().isForbidden());

		perform(get(base()), outsider).andExpect(status().isForbidden());
		perform(delete(item(sofa)), outsider).andExpect(status().isForbidden());
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM moving_item WHERE deleted_at IS NULL AND included = TRUE", Integer.class))
			.isEqualTo(3);
	}

	@Test
	void itemsOfAnotherProjectCannotBeReachedThroughThisProject() throws Exception {
		Long otherProjectId = createProjectWithLayout(outsider);
		long otherSofa = data(perform(post("/api/projects/{id}/moving-items/imports", otherProjectId), outsider)
			.andExpect(status().isOk())).get("inventory").get("items").get(0).get("id").asLong();

		perform(put(item(otherSofa)).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"FURNITURE\",\"name\":\"훔친 소파\",\"quantity\":1}"), owner)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MOVING_ITEM_404"));
		perform(patch(item(otherSofa) + "/inclusion").contentType(MediaType.APPLICATION_JSON)
			.content("{\"included\":false}"), owner).andExpect(status().isNotFound());
		perform(delete(item(otherSofa)), owner).andExpect(status().isNotFound());

		JsonNode untouched = data(perform(get("/api/projects/{id}/moving-items", otherProjectId), outsider));
		assertThat(untouched.get("items").get(0).get("name").asString()).isEqualTo("3인 소파");
		assertThat(untouched.get("summary").get("includedCount").asInt()).isEqualTo(3);
	}

	@Test
	void deletedItemIsGoneAndCannotBeDeletedTwice() throws Exception {
		importOwned(owner);
		long box = data(perform(post(base()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1}"), owner))
			.get("items").get(3).get("id").asLong();
		JsonNode inventory = data(perform(delete(item(box)), owner).andExpect(status().isOk()));
		assertThat(inventory.get("items")).hasSize(3);
		perform(delete(item(box)), owner).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MOVING_ITEM_404"));
		perform(put(item(box)).contentType(MediaType.APPLICATION_JSON)
			.content("{\"kind\":\"BOX\",\"name\":\"박스\",\"quantity\":1}"), owner)
			.andExpect(status().isNotFound());
	}

	private Long createProjectWithLayout(AppUser user) {
		Long id = projectService.createProject(user.getId(), "이사할 집", LocalDate.of(2027, 3, 1),
			UUID.randomUUID().toString()).id();
		documentService.open(id, user.getId());
		jdbcTemplate.update("UPDATE workspace_document SET pages = ? WHERE project_id = ?", PAGES, id);
		return id;
	}

	private JsonNode importOwned(AppUser user) throws Exception {
		return data(perform(post(base() + "/imports"), user).andExpect(status().isOk()));
	}

	private ResultActions perform(MockHttpServletRequestBuilder request, AppUser user) throws Exception {
		return mockMvc.perform(request.with(login(user)).with(csrf()));
	}

	private String base() {
		return "/api/projects/" + projectId + "/moving-items";
	}

	private String item(long itemId) {
		return base() + "/" + itemId;
	}

	private JsonNode data(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
	}

	private static List<String> sourceIds(JsonNode items) {
		List<String> ids = new ArrayList<>();
		items.forEach(item -> ids.add(item.get("sourceFurnitureId").asString()));
		return ids;
	}

	private static JsonNode room(JsonNode inventory, String roomKey) {
		for (JsonNode room : inventory.get("rooms")) {
			if (roomKey.equals(room.get("roomKey").asString())) {
				return room;
			}
		}
		throw new AssertionError("방 없음: " + roomKey);
	}

	private static JsonNode kind(JsonNode kinds, String kind) {
		for (JsonNode group : kinds) {
			if (kind.equals(group.get("kind").asString())) {
				return group;
			}
		}
		throw new AssertionError("종류 없음: " + kind);
	}

	private static BigDecimal decimal(JsonNode node) {
		return new BigDecimal(node.asString());
	}

	private AppUser completedUser(String name) {
		AppUser user = userRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		userRepository.completeSignup(user);
		return user;
	}

	private RequestPostProcessor login(AppUser user) {
		return oauth2Login().oauth2User(new NaisaOAuth2User(user.getId(), user.getDisplayName(),
			Map.of("id", "test-" + user.getId()), List.of(new SimpleGrantedAuthority("ROLE_USER"))));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM moving_item");
		jdbcTemplate.update("DELETE FROM share_link");
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
