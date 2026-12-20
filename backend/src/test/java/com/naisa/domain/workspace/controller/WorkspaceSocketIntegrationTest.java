package com.naisa.domain.workspace.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Import;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.floorplan.service.FloorPlanCleanupService;
import com.naisa.domain.floorplan.service.FloorPlanImageService;
import com.naisa.domain.member.service.InviteService;
import com.naisa.domain.member.service.MemberService;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.MoveProjectRepository;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.RefreshTokenRepository;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.workspace.repository.EditEventRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;
import com.naisa.domain.workspace.service.VersionService;
import com.naisa.domain.workspace.service.WorkspaceAiQueryService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(WorkspaceSocketIntegrationTest.MutableClockConfig.class)
class WorkspaceSocketIntegrationTest {

	private static final String ORIGIN = "http://localhost:5173";

	@LocalServerPort
	private int port;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private WorkspaceSocketHandler handler;
	@Autowired
	private WorkspaceDocumentService documentService;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private MoveProjectRepository moveProjectRepository;
	@Autowired
	private ProjectMemberRepository projectMemberRepository;
	@Autowired
	private WorkspaceDocumentRepository documentRepository;
	@Autowired
	private EditEventRepository eventRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Autowired
	private MemberService memberService;
	@Autowired
	private InviteService inviteService;
	@Autowired
	private VersionService versionService;
	@Autowired
	private WorkspaceAiQueryService aiQueryService;
	@Autowired
	private FloorPlanImageService imageService;
	@Autowired
	private FloorPlanCleanupService cleanupService;
	@Autowired
	private TokenService tokenService;
	@Autowired
	private RefreshTokenRepository refreshTokenRepository;
	@Autowired
	@Qualifier("testSecurityClock")
	private MutableClock clock;

	private final HttpClient http = HttpClient.newHttpClient();
	private final List<Client> clients = new ArrayList<>();
	private AppUser owner;
	private AppUser member;
	private Long projectId;

	@BeforeEach
	void setUp() {
		clock.reset();
		cleanDatabase();
		owner = user("소유자");
		member = user("참여자");
		projectId = projectService.createProject(owner.getId(), "성수동 집", LocalDate.now(), null,
			UUID.randomUUID().toString()).id();
	}

	@AfterEach
	void tearDown() {
		clients.forEach(client -> client.socket.abort());
		cleanDatabase();
	}

	/**
	 * #64: A 영역 기능을 한 사용자 흐름으로 잇는다. 각 기능의 세부 경우는 기능별 테스트가 맡고,
	 * 여기서는 기능 사이 연결(초대한 사람이 같은 문서를 편집하고, 그 편집이 버전·AI 조회·이미지 정리까지 이어지는지)을 본다.
	 */
	@Test
	void wholeWorkspaceFlowFromInviteToRevoke() throws Exception {
		Map<String, Long> took = new LinkedHashMap<>();
		long mark = System.nanoTime();

		// 1. 초대: 소유자가 편집자 링크를 만들고, 참여자가 코드로 들어온다.
		String code = inviteService.saveLink(projectId, owner.getId(), ProjectRole.EDITOR, false, null).code();
		assertThat(inviteService.join(code, member.getId(), null).role()).isEqualTo(ProjectRole.EDITOR);
		mark = lap(took, "초대·수락", mark);

		// 2. 공동 편집: 평면도와 방, 겹친 가구 둘이 있는 페이지를 넣고 서로에게 전달된다.
		String planned = UUID.randomUUID().toString();
		imageService.upload(projectId, owner.getId(), planned, png(1));
		Client ownerSocket = connect(owner);
		Client memberSocket = connect(member);
		ownerSocket.edit(UUID.randomUUID(), """
			{"type":"insert","target":"page","pageId":"flow","value":{"id":"flow","name":"흐름","wallpaper":"ivory",
			"floorPlan":{"imageId":"%s","width":8000,"depth":6000},
			"rooms":[{"id":"room-1","name":"거실","width":4000,"depth":3000,"height":2300,"x":0,"z":0,"openings":[]}],
			"furniture":[%s,%s]}}""".formatted(planned, box("box-1", 1), box("box-2", 2)));
		memberSocket.edit(UUID.randomUUID(),
			"{\"type\":\"set\",\"target\":\"page\",\"pageId\":\"flow\",\"value\":{\"wallpaper\":\"sky\"}}");
		for (Client client : List.of(ownerSocket, memberSocket)) {
			assertThat(client.next("edit").get("seq").longValue()).isEqualTo(1);
			assertThat(client.next("edit").get("seq").longValue()).isEqualTo(2);
		}
		mark = lap(took, "공동 편집", mark);

		// 3. 이름 변경: 저장된 이름이 두 사람에게 간다.
		projectService.updateProject(projectId, owner.getId(), "망원동 집", LocalDate.now(), null);
		ownerSocket.send("{\"type\":\"renamed\"}");
		for (Client client : List.of(ownerSocket, memberSocket)) {
			assertThat(client.next("project").get("name").stringValue()).isEqualTo("망원동 집");
		}
		mark = lap(took, "이름 알림", mark);

		// 4. 버전: 평면도를 가리키는 지금 상태를 저장한다.
		versionService.save(projectId, owner.getId(), "1차 배치");
		mark = lap(took, "버전 저장", mark);

		// 5. AI 조회: 편집 결과와 겹침이 챗봇 Tool 결과에 보인다.
		JsonNode spaces = page(aiQueryService.findSpaces(projectId, member.getId()), "flow");
		assertThat(spaces.get("rooms").get(0).get("name").stringValue()).isEqualTo("거실");
		JsonNode layout = page(aiQueryService.findLayout(projectId, member.getId()), "flow");
		assertThat(layout.get("furniture")).hasSize(2)
			.allSatisfy(item -> assertThat(item.get("issues")).isNotEmpty());
		mark = lap(took, "AI 조회", mark);

		// 6. 정리: 페이지를 지워도 버전이 가리키는 평면도는 남고, 아무도 안 쓰는 이미지만 지운다.
		String unused = UUID.randomUUID().toString();
		imageService.upload(projectId, owner.getId(), unused, png(2));
		ownerSocket.edit(UUID.randomUUID(), "{\"type\":\"remove\",\"target\":\"page\",\"pageId\":\"flow\"}");
		assertThat(memberSocket.next("edit").get("seq").longValue()).isEqualTo(3);
		assertThat(cleanupService.cleanUp(LocalDateTime.now(ZoneOffset.UTC).plusHours(25))).isEqualTo(1);
		assertThat(jdbcTemplate.queryForList("SELECT image_id FROM floor_plan_image", String.class))
			.containsExactly(planned);
		mark = lap(took, "이미지 정리", mark);

		// 7. 권한 회수: 내보낸 참여자의 연결은 4403으로 끊기고, 소유자는 그대로다.
		memberService.remove(projectId, owner.getId(), member.getId());
		assertThat(memberSocket.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(ownerSocket.closed).isNotDone();
		lap(took, "권한 회수", mark);

		System.out.println("[#64 workspace flow] " + took);
	}

	private static long lap(Map<String, Long> took, String step, long mark) {
		long now = System.nanoTime();
		took.put(step, (now - mark) / 1_000_000);
		return now;
	}

	private static JsonNode page(JsonNode result, String pageId) {
		return result.get("pages").valueStream().filter(page -> page.get("id").stringValue().equals(pageId))
			.findFirst().orElseThrow();
	}

	private static String box(String id, int number) {
		return ("{\"id\":\"%s\",\"number\":%d,\"kind\":\"box\",\"name\":\"상자\",\"status\":\"OWNED\","
			+ "\"width\":600,\"depth\":600,\"height\":600,\"x\":1000,\"z\":1000,\"rotation\":0}").formatted(id, number);
	}

	private static byte[] png(int seed) throws java.io.IOException {
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(20, 10,
			java.awt.image.BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, seed);
		java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	@Test
	void deliversEditsInOneOrderAndKeepsThem() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
		Client first = connect(owner);
		Client second = connect(member);

		first.edit(UUID.randomUUID(), wallpaper(first, "sky"));
		second.edit(UUID.randomUUID(), name(second, "하늘색 안"));

		for (Client client : List.of(first, second)) {
			JsonNode one = client.next("edit");
			JsonNode two = client.next("edit");
			assertThat(one.get("seq").longValue()).isEqualTo(1);
			assertThat(two.get("seq").longValue()).isEqualTo(2);
		}
		JsonNode page = connect(owner).init.get("pages").get(0);
		assertThat(page.get("wallpaper").stringValue()).isEqualTo("sky");
		assertThat(page.get("name").stringValue()).isEqualTo("하늘색 안");
	}

	@Test
	void appliesResentEditOnlyOnce() throws Exception {
		Client client = connect(owner);
		UUID eventId = UUID.randomUUID();
		client.edit(eventId, wallpaper(client, "sky"));
		client.next("edit");
		client.edit(UUID.randomUUID(), wallpaper(client, "sand"));
		client.next("edit");

		Client reconnected = connect(owner);
		reconnected.edit(eventId, wallpaper(reconnected, "sky"));

		assertThat(reconnected.next("ack").get("eventId").stringValue()).isEqualTo(eventId.toString());
		assertThat(eventRepository.count(projectId)).isEqualTo(2);
		assertThat(connect(owner).init.get("pages").get(0).get("wallpaper").stringValue()).isEqualTo("sand");
	}

	@Test
	void appliesResentEditOnlyOnceEvenAfterManyEdits() throws Exception {
		Client client = connect(owner);
		UUID eventId = UUID.randomUUID();
		client.edit(eventId, wallpaper(client, "sky"));
		client.next("edit");
		for (int count = 0; count < 1_001; count++) {
			client.edit(UUID.randomUUID(), wallpaper(client, "sand"));
			client.next("edit");
		}

		client.edit(eventId, wallpaper(client, "sky"));

		client.next("ack");
		assertThat(connect(owner).init.get("pages").get(0).get("wallpaper").stringValue()).isEqualTo("sand");
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM edit_event WHERE delta IS NOT NULL", Long.class))
			.isEqualTo(1_000);
	}

	@Test
	void deletesOnlyOldEvents() throws Exception {
		Client client = connect(owner);
		for (String wallpaper : List.of("sky", "sand")) {
			client.edit(UUID.randomUUID(), wallpaper(client, wallpaper));
			client.next("edit");
		}
		LocalDateTime saved = jdbcTemplate.queryForObject("SELECT created_at FROM edit_event WHERE seq = 2",
			LocalDateTime.class);
		assertThat(Duration.between(saved, LocalDateTime.now(ZoneOffset.UTC)).abs()).isLessThan(Duration.ofMinutes(1));
		jdbcTemplate.update("UPDATE edit_event SET created_at = ? WHERE seq = 1",
			LocalDateTime.now(ZoneOffset.UTC).minusDays(31));

		documentService.deleteOldEvents();

		assertThat(eventRepository.count(projectId)).isEqualTo(1);
	}

	@Test
	void rejectsInvalidEditWithoutChangingAnything() throws Exception {
		Client client = connect(owner);

		client.edit(UUID.randomUUID(), wallpaper(client, "neon"));

		client.next("reject");
		JsonNode init = connect(owner).init;
		assertThat(init.get("seq").longValue()).isZero();
		assertThat(init.get("pages").get(0).get("wallpaper").stringValue()).isEqualTo("ivory");
	}

	@Test
	void acceptsLargePage() throws Exception {
		Client client = connect(owner);
		String item = "{\"id\":\"item-%d\",\"number\":1,\"kind\":\"box\",\"name\":\"상자\",\"status\":\"OWNED\","
			+ "\"width\":300,\"depth\":300,\"height\":300,\"x\":1234.5678,\"z\":1234.5678,\"rotation\":0}";
		String furniture = IntStream.range(0, 500).mapToObj(item::formatted).collect(Collectors.joining(","));

		client.edit(UUID.randomUUID(), ("{\"type\":\"insert\",\"target\":\"page\",\"pageId\":\"large\",\"value\":"
			+ "{\"id\":\"large\",\"name\":\"큰 집\",\"wallpaper\":\"ivory\",\"rooms\":[],\"furniture\":[%s]}}")
			.formatted(furniture));

		client.next("edit");
		assertThat(connect(owner).init.get("pages").get(0).get("furniture")).hasSize(500);
	}

	@Test
	void showsWhoIsLookingAtWhichPage() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);
		Client first = connect(owner);
		assertThat(first.next("participants").get("participants")).hasSize(1);

		Client second = connect(member);
		assertThat(second.init.get("role").stringValue()).isEqualTo("VIEWER");
		assertThat(first.next("participants").get("participants")).hasSize(2);

		second.send("{\"type\":\"look\",\"pageId\":\"page-a\"}");
		JsonNode looking = first.next("participants").get("participants").get(1);
		assertThat(looking.get("displayName").stringValue()).isEqualTo("참여자");
		assertThat(looking.get("pageId").stringValue()).isEqualTo("page-a");

		second.socket.sendClose(WebSocket.NORMAL_CLOSURE, "");
		assertThat(first.next("participants").get("participants")).hasSize(1);
	}

	@Test
	void tellsEveryoneTheSavedNameAfterRename() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);
		Client renamer = connect(owner);
		Client watcher = connect(member);
		assertThat(watcher.init.get("name").stringValue()).isEqualTo("성수동 집");

		projectService.updateProject(projectId, owner.getId(), "망원동 집", LocalDate.now(), null);
		// 화면이 보낸 이름은 받지 않는다. 저장된 이름만 알린다.
		renamer.send("{\"type\":\"renamed\",\"name\":\"저장 안 된 이름\"}");

		for (Client client : List.of(renamer, watcher)) {
			assertThat(client.next("project").get("name").stringValue()).isEqualTo("망원동 집");
		}
		assertThat(connect(member).init.get("name").stringValue()).isEqualTo("망원동 집");
	}

	@Test
	void doesNotResendANameThatHasNotChanged() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);
		Client renamer = connect(owner);
		Client watcher = connect(member);

		// 저장하지 않고 알리기만 하면 보낼 것이 없다.
		renamer.send("{\"type\":\"renamed\"}");
		renamer.send("{\"type\":\"renamed\"}");

		assertThat(renamer.untilPong()).noneMatch(message -> message.contains("\"project\""));
		assertThat(watcher.untilPong()).noneMatch(message -> message.contains("\"project\""));

		projectService.updateProject(projectId, owner.getId(), "망원동 집", LocalDate.now(), null);
		renamer.send("{\"type\":\"renamed\"}");
		renamer.send("{\"type\":\"renamed\"}");
		// 보낸 사람의 pong까지 받아야 두 알림이 모두 처리된 뒤다.
		assertThat(renamer.untilPong()).filteredOn(message -> message.contains("\"project\"")).hasSize(1);
		assertThat(watcher.untilPong()).filteredOn(message -> message.contains("\"project\"")).hasSize(1);
	}

	@Test
	void ignoresRenameNoticeFromSomeoneWhoCannotRename() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);
		Client owners = connect(owner);
		Client viewer = connect(member);

		viewer.send("{\"type\":\"renamed\"}");

		assertThat(viewer.untilPong()).noneMatch(message -> message.contains("\"project\""));
		assertThat(owners.untilPong()).noneMatch(message -> message.contains("\"project\""));
	}

	@Test
	void doesNotSendInitWhenTheAccessTokenExpiresWhileWaitingForTheProjectLock() throws Exception {
		ReentrantLock lock = (ReentrantLock) handler.roomLock(projectId);
		String token = tokenService.issue(owner.getId()).accessToken();
		Client client = new Client("");
		lock.lock();
		try {
			client.socket = http.newWebSocketBuilder().header("Origin", ORIGIN).subprotocols("naisa", "naisa.jwt." + token)
				.buildAsync(URI.create("ws://localhost:%d/api/workspaces/%d/socket".formatted(port, projectId)), client)
				.join();
			clients.add(client);
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
			while (!lock.hasQueuedThreads() && System.nanoTime() < deadline) Thread.sleep(10);
			assertThat(lock.hasQueuedThreads()).isTrue();
			clock.advance(Duration.ofMinutes(3));
		}
		finally {
			lock.unlock();
		}

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(client.messages.stream().noneMatch(message -> message.contains("\"init\""))).isTrue();
	}

	@Test
	void disconnectsRenameNoticeFromSomeoneWhoLostAccess() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
		Client stranger = connect(member);
		Client owners = connect(owner);
		projectMemberRepository.deleteAll();

		stranger.send("{\"type\":\"renamed\"}");

		assertThat(stranger.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(owners.messages.stream().noneMatch(message -> message.contains("\"project\""))).isTrue();
	}

	@Test
	void viewerCannotEdit() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);
		Client viewer = connect(member);

		viewer.edit(UUID.randomUUID(), wallpaper(viewer, "sky"));

		assertThat(viewer.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(eventRepository.count(projectId)).isZero();
	}

	@Test
	void disconnectsWhenAccessIsRevoked() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
		Client editor = connect(member);
		Client idle = connect(member);
		projectMemberRepository.deleteAll();

		editor.edit(UUID.randomUUID(), wallpaper(editor, "sky"));
		handler.checkAccess();

		assertThat(editor.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(idle.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(eventRepository.count(projectId)).isZero();
	}

	@Test
	void reconnectsWithNewRole() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
		Client client = connect(member);
		projectMemberRepository.deleteAll();
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.VIEWER);

		handler.checkAccess();

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(connect(member).init.get("role").stringValue()).isEqualTo("VIEWER");
	}

	@Test
	void appliesRoleChangeAndRemovalWithoutWaitingForTheCheck() throws Exception {
		projectMemberRepository.insert(projectId, member.getId(), ProjectRole.EDITOR);
		Client client = connect(member);

		memberService.changeRole(projectId, owner.getId(), member.getId(), ProjectRole.VIEWER);

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		Client viewer = connect(member);
		assertThat(viewer.init.get("role").stringValue()).isEqualTo("VIEWER");

		memberService.remove(projectId, owner.getId(), member.getId());

		assertThat(viewer.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
	}

	@Test
	void disconnectsAfterLogout() throws Exception {
		Client client = connect(owner);
		client.send("{\"type\":\"ping\"}");
		client.next("pong");

		logout(client.cookie);

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
	}

	@Test
	void authenticatesTheWebSocketUpgradeWithASubprotocolJwt() throws Exception {
		Client client = connectWithJwt(owner, false);

		assertThat(client.init.get("role").stringValue()).isEqualTo("OWNER");
	}

	@Test
	void disconnectsBearerWebSocketWhenItsAccessTokenExpires() throws Exception {
		Client client = connectWithJwt(owner, true);

		clock.advance(Duration.ofMinutes(3));
		handler.checkAccess();

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
	}

	@Test
	void rejectsAnEditWhenTheAccessTokenExpiresWhileWaitingForTheProjectLock() throws Exception {
		Client client = connectWithJwt(owner, true);
		ReentrantLock lock = (ReentrantLock) handler.roomLock(projectId);
		lock.lock();
		try {
			client.edit(UUID.randomUUID(), wallpaper(client, "sky"));
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
			while (!lock.hasQueuedThreads() && System.nanoTime() < deadline) Thread.sleep(10);
			assertThat(lock.hasQueuedThreads()).isTrue();
			clock.advance(Duration.ofMinutes(3));
		}
		finally {
			lock.unlock();
		}

		assertThat(client.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4403);
		assertThat(connect(owner).init.get("pages").get(0).get("wallpaper").stringValue()).isEqualTo("ivory");
	}

	@Test
	void refusesStrangersAndOtherSites() throws Exception {
		String ownerCookie = login(owner);

		assertHandshakeStatus(login(member), ORIGIN, projectId, 403);
		assertHandshakeStatus("", ORIGIN, projectId, 401);
		assertHandshakeStatus(loginWithoutJwtDetails(owner), ORIGIN, projectId, 401);
		assertHandshakeStatus(ownerCookie, "https://evil.example", projectId, 403);
		assertHandshakeStatus(ownerCookie, ORIGIN, projectId + 1_000, 404);
	}

	private void assertHandshakeStatus(String cookie, String origin, Long id, int status) {
		assertThatThrownBy(() -> open(cookie, origin, id, new Client(cookie)).join())
			.isInstanceOf(CompletionException.class)
			.cause()
			.isInstanceOfSatisfying(WebSocketHandshakeException.class,
				exception -> assertThat(exception.getResponse().statusCode()).isEqualTo(status));
	}

	private Client connect(AppUser user) throws Exception {
		String cookie = login(user);
		Client client = new Client(cookie);
		client.socket = open(cookie, ORIGIN, projectId, client).join();
		clients.add(client);
		client.init = client.next("init");
		return client;
	}

	private Client connectWithJwt(AppUser user, boolean bearerHeader) throws Exception {
		String token = tokenService.issue(user.getId()).accessToken();
		Client client = new Client("");
		WebSocket.Builder builder = http.newWebSocketBuilder().header("Origin", ORIGIN);
		if (bearerHeader) builder.header("Authorization", "Bearer " + token).subprotocols("naisa");
		else builder.subprotocols("naisa", "naisa.jwt." + token);
		client.socket = builder.buildAsync(
			URI.create("ws://localhost:%d/api/workspaces/%d/socket".formatted(port, projectId)), client).join();
		clients.add(client);
		client.init = client.next("init");
		return client;
	}

	private CompletableFuture<WebSocket> open(String cookie, String origin, Long id, WebSocket.Listener listener) {
		return http.newWebSocketBuilder()
			.header("Cookie", cookie)
			.header("Origin", origin)
			.buildAsync(URI.create("ws://localhost:%d/api/workspaces/%d/socket".formatted(port, id)), listener);
	}

	private String login(AppUser user) throws Exception {
		return login(user, "/test/login/");
	}

	private String loginWithoutJwtDetails(AppUser user) throws Exception {
		return login(user, "/test/login-session-only/");
	}

	private String login(AppUser user, String path) throws Exception {
		HttpResponse<Void> response = http.send(
			HttpRequest.newBuilder(uri(path + user.getId())).build(), HttpResponse.BodyHandlers.discarding());
		return response.headers().allValues("Set-Cookie").stream()
			.filter(cookie -> cookie.startsWith("NAISA_SESSION="))
			.findFirst().orElseThrow().split(";")[0];
	}

	private void logout(String cookie) throws Exception {
		String csrf = UUID.randomUUID().toString();
		HttpResponse<Void> response = http.send(HttpRequest.newBuilder(uri("/api/auth/logout"))
			.header("Cookie", cookie + "; XSRF-TOKEN=" + csrf)
			.header("X-XSRF-TOKEN", csrf)
			.POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
		assertThat(response.statusCode()).isEqualTo(200);
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}

	private static String wallpaper(Client client, String wallpaper) {
		return setPage(client, "wallpaper", wallpaper);
	}

	private static String name(Client client, String name) {
		return setPage(client, "name", name);
	}

	private static String setPage(Client client, String key, String value) {
		String pageId = client.init.get("pages").get(0).get("id").stringValue();
		return "{\"type\":\"set\",\"target\":\"page\",\"pageId\":\"%s\",\"value\":{\"%s\":\"%s\"}}"
			.formatted(pageId, key, value);
	}

	private AppUser user(String displayName) {
		AppUser user = appUserRepository.save(new AppUser(displayName, displayName + "@example.com"));
		user.completeSignup(displayName);
		appUserRepository.completeSignup(user);
		return user;
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM project_invite_attempt");
		jdbcTemplate.update("DELETE FROM project_invite_link");
		jdbcTemplate.update("DELETE FROM floor_plan_image");
		jdbcTemplate.update("DELETE FROM file_asset");
		jdbcTemplate.update("DELETE FROM layout_version");
		eventRepository.deleteAll();
		documentRepository.deleteAll();
		projectMemberRepository.deleteAll();
		moveProjectRepository.deleteAll();
		refreshTokenRepository.deleteAll();
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}

	@TestConfiguration
	static class MutableClockConfig {
		@Bean("testSecurityClock")
		@Primary
		MutableClock testSecurityClock() {
			return new MutableClock();
		}
	}

	static final class MutableClock extends Clock {
		private Instant instant = Instant.parse("2026-12-11T00:00:00Z");
		void reset() { instant = Instant.parse("2026-12-11T00:00:00Z"); }
		void advance(Duration duration) { instant = instant.plus(duration); }
		@Override public ZoneId getZone() { return ZoneId.of("UTC"); }
		@Override public Clock withZone(ZoneId zone) { return this; }
		@Override public Instant instant() { return instant; }
	}

	private class Client implements WebSocket.Listener {

		private final String cookie;
		private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
		private final CompletableFuture<Integer> closed = new CompletableFuture<>();
		private final StringBuilder partial = new StringBuilder();
		private WebSocket socket;
		private JsonNode init;

		Client(String cookie) {
			this.cookie = cookie;
		}

		void send(String message) {
			socket.sendText(message, true).join();
		}

		void edit(UUID eventId, String operation) {
			send("{\"type\":\"edit\",\"eventId\":\"%s\",\"operations\":[%s]}".formatted(eventId, operation));
		}

		/** ping을 보내 답이 올 때까지 받은 메시지. 앞서 보낸 메시지의 처리가 끝났는지 확인할 때 쓴다. */
		List<String> untilPong() throws Exception {
			send("{\"type\":\"ping\"}");
			List<String> received = new ArrayList<>();
			while (true) {
				String message = messages.poll(5, TimeUnit.SECONDS);
				assertThat(message).as("pong 메시지").isNotNull();
				if (objectMapper.readTree(message).get("type").stringValue().equals("pong")) {
					return received;
				}
				received.add(message);
			}
		}

		/** 다른 종류의 메시지는 건너뛴다. */
		JsonNode next(String type) throws Exception {
			while (true) {
				String message = messages.poll(5, TimeUnit.SECONDS);
				assertThat(message).as("%s 메시지", type).isNotNull();
				JsonNode json = objectMapper.readTree(message);
				if (json.get("type").stringValue().equals(type)) {
					return json;
				}
			}
		}

		@Override
		public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
			partial.append(data);
			if (last) {
				messages.add(partial.toString());
				partial.setLength(0);
			}
			webSocket.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
			closed.complete(statusCode);
			return null;
		}
	}
}
