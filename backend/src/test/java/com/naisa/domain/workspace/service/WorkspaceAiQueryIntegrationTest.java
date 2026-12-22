package com.naisa.domain.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;
import com.naisa.global.exception.BusinessException;

/** 남이사 AI에 넘길 공간·배치 정보를 저장된 워크스페이스에서 어떻게 만드는지 확인한다. */
@SpringBootTest
@ActiveProfiles("test")
class WorkspaceAiQueryIntegrationTest {

	@Autowired
	private WorkspaceAiQueryService queryService;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private WorkspaceDocumentRepository documentRepository;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private AppUser owner;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		owner = completedUser("소유자");
		projectId = projectService.createProject(owner.getId(), "성수동 집", LocalDate.of(2027, 3, 1), null,
			UUID.randomUUID().toString()).id();
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void spacesIncludePositionsAndOpenings() throws Exception {
		storeExample("방 사이에 걸치면 어느 방에도 속하지 않는다");
		storeExample("남쪽 문이 열리는 자리를 막으면 알린다");

		JsonNode result = queryService.findSpaces(projectId, owner.getId());

		assertThat(result.get("unit").asString()).isEqualTo("mm");
		assertThat(result.get("notAvailable").booleanValue()).isFalse();
		JsonNode bedroom = result.get("pages").get(0).get("rooms").get(1);
		assertThat(bedroom.get("name").asString()).isEqualTo("침실");
		assertThat(bedroom.get("x").doubleValue()).isEqualTo(4120);
		assertThat(bedroom.get("z").doubleValue()).isZero();
		assertThat(bedroom.get("width").doubleValue()).isEqualTo(3000);
		JsonNode door = result.get("pages").get(0).get("rooms").get(0).get("openings").get(0);
		assertThat(door.get("type").asString()).isEqualTo("door");
		assertThat(door.get("wall").asString()).isEqualTo("south");
		assertThat(door.get("offset").doubleValue()).isZero();
		assertThat(door.get("width").doubleValue()).isEqualTo(900);
		assertThat(door.has("hinge") && door.has("swing")).as("문은 경첩·여는 방향이 늘 있다(없으면 화면과 같은 기본값)").isTrue();
		assertThat(result.get("pages").get(0).get("northUnknown").booleanValue())
			.as("방향을 정하지 않은 페이지는 모른다고 알려 챗봇이 묻게 한다").isTrue();
		assertThat(result.get("pages").get(0).has("north")).isFalse();
	}

	@Test
	void spacesIncludeTheRealNorthWhenTheUserSetIt() throws Exception {
		storeExample("남쪽 문이 열리는 자리를 막으면 알린다", true, 90.0);

		JsonNode page = queryService.findSpaces(projectId, owner.getId()).get("pages").get(0);

		assertThat(page.get("north").doubleValue()).isEqualTo(90);
		assertThat(page.has("northUnknown")).isFalse();
	}

	@Test
	void layoutIncludesRoomAndIssuesPerPage() throws Exception {
		storeExample("방 사이에 걸치면 어느 방에도 속하지 않는다");
		storeExample("남쪽 문이 열리는 자리를 막으면 알린다");

		JsonNode result = queryService.findLayout(projectId, owner.getId());

		assertThat(result.get("notAvailable").booleanValue()).isFalse();
		JsonNode first = result.get("pages").get(0).get("furniture");
		assertThat(first.get(0).get("room").isNull()).isTrue();
		assertThat(first.get(0).get("issues").get(0).get("type").asString()).isEqualTo("collision");
		assertThat(first.get(0).get("issues").get(0).get("message").asString())
			.isEqualTo("벽과 겹치거나 방 밖에 있어요");
		assertThat(first.get(0).get("rotation").intValue()).isEqualTo(90);
		assertThat(first.get(1).get("room").asString()).isEqualTo("침실");
		assertThat(first.get(1).get("number").intValue()).isEqualTo(2);
		assertThat(first.get(1).has("issues")).isFalse();

		JsonNode second = result.get("pages").get(1).get("furniture").get(0);
		assertThat(second.get("room").asString()).isEqualTo("거실");
		assertThat(second.get("issues").get(0).get("type").asString()).isEqualTo("door");
		assertThat(second.get("issues").get(0).get("message").asString()).isEqualTo("거실 문이 열리는 자리예요");
	}

	@Test
	void layoutLimitsIssueMessagesForTheModel() throws Exception {
		// 같은 자리에 침대 60개: 가구마다 59개, 모두 3,540개의 겹침 문장이 생긴다.
		ArrayNode pages = objectMapper.createArrayNode();
		ObjectNode page = pages.addObject().put("id", "crowded").put("name", "겹친 방").put("wallpaper", "ivory");
		page.putArray("rooms").addObject()
			.put("id", "room").put("name", "거실")
			.put("x", 0).put("z", 0).put("width", 6000).put("depth", 6000).put("height", 2300)
			.putArray("openings");
		ArrayNode furniture = page.putArray("furniture");
		for (int i = 0; i < 60; i++) {
			furniture.addObject()
				.put("id", "bed-" + i).put("kind", "bed").put("name", "침대").put("number", i + 1)
				.put("width", 1500).put("depth", 2000).put("height", 450)
				.put("x", 3000).put("z", 3000).put("rotation", 0);
		}
		documentRepository.insertIfAbsent(projectId, pages.toString(), LocalDateTime.now());

		JsonNode result = queryService.findLayout(projectId, owner.getId());
		JsonNode items = result.get("pages").get(0).get("furniture");

		int shown = 0;
		for (JsonNode item : items) {
			int count = item.get("issues").size();
			assertThat(count).isLessThanOrEqualTo(WorkspaceAiQueryService.ISSUES_PER_FURNITURE);
			assertThat(item.get("issueCount").intValue()).isEqualTo(59);
			shown += count;
		}
		assertThat(shown).isEqualTo(WorkspaceAiQueryService.ISSUES_PER_RESPONSE);
		assertThat(result.get("omittedIssues").intValue()).isEqualTo(60 * 59 - shown);
		// 상한을 넘긴 뒤 가구도 간섭이 있다는 사실과 개수는 남는다.
		assertThat(items.get(59).get("issues")).isEmpty();
	}

	@Test
	void pageWithoutRoomsHasNoIssues() throws Exception {
		storeExample("벽을 넘으면 알린다", false);

		JsonNode furniture = queryService.findLayout(projectId, owner.getId()).get("pages").get(0).get("furniture");

		assertThat(furniture).isNotEmpty();
		furniture.forEach(item -> {
			assertThat(item.get("room").isNull()).isTrue();
			assertThat(item.has("issues")).isFalse();
		});
	}

	@Test
	void emptyWorkspaceIsNotAvailable() {
		assertThat(queryService.findSpaces(projectId, owner.getId()).get("notAvailable").booleanValue()).isTrue();
		assertThat(queryService.findLayout(projectId, owner.getId()).get("notAvailable").booleanValue()).isTrue();
	}

	@Test
	void outsiderCannotRead() {
		AppUser outsider = completedUser("모르는 사람");
		assertThatThrownBy(() -> queryService.findLayout(projectId, outsider.getId()))
			.isInstanceOf(BusinessException.class);
	}

	/** 화면과 서버가 함께 쓰는 간섭 예시를 페이지 하나로 저장한다. */
	private void storeExample(String name) throws Exception {
		storeExample(name, true);
	}

	/** 방을 빼고 저장하면 방을 모두 지운 뒤 가구만 남은 페이지가 된다. */
	private void storeExample(String name, boolean withRooms) throws Exception {
		storeExample(name, withRooms, null);
	}

	private void storeExample(String name, boolean withRooms, Double north) throws Exception {
		JsonNode examples = objectMapper.readTree(getClass().getResourceAsStream("/placement-issues.json"));
		JsonNode example = examples.valueStream()
			.filter(each -> each.get("name").asString().equals(name))
			.findFirst()
			.orElseThrow();
		ArrayNode pages = documentRepository.find(projectId)
			.map(document -> (ArrayNode) objectMapper.readTree(document.pages()))
			.orElseGet(objectMapper::createArrayNode);
		pages.addObject()
			.put("id", UUID.randomUUID().toString())
			.put("name", "페이지 " + (pages.size() + 1))
			.put("wallpaper", "ivory")
			.set("rooms", withRooms ? example.get("page").get("rooms").deepCopy() : objectMapper.createArrayNode())
			.set("furniture", example.get("page").get("furniture").deepCopy());
		if (north != null) ((tools.jackson.databind.node.ObjectNode) pages.get(pages.size() - 1)).put("north", north);
		if (documentRepository.update(projectId, 1, pages.toString(), LocalDateTime.now()) == 0) {
			documentRepository.insertIfAbsent(projectId, pages.toString(), LocalDateTime.now());
		}
	}

	private AppUser completedUser(String name) {
		AppUser user = appUserRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		appUserRepository.completeSignup(user);
		return user;
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM edit_event");
		jdbcTemplate.update("DELETE FROM workspace_document");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}
}
