package com.naisa.domain.floorplanscan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.floorplanscan.integration.FloorPlanScanProperties;
import com.naisa.domain.floorplanscan.integration.FloorPlanVisionClient;
import com.naisa.domain.floorplanscan.repository.FloorPlanScanRepository;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest(properties = {
	"naisa.ai.api-key=test-key",
	"naisa.floor-plan-scan.daily-limit=3",
	"naisa.floor-plan-scan.retry-backoff=10ms"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FloorPlanScanIntegrationTest {

	private static final String TWO_ROOMS = """
		{"plan":true,"scale":{"x1":100,"y1":500,"x2":140,"y2":500,"mm":900},
		 "rooms":[{"name":"거실","x":100,"y":100,"w":400,"h":500,
		   "openings":[{"type":"window","wall":"south","from":150,"to":450}]},
		  {"name":"방1","x":500,"y":100,"w":300,"h":300,
		   "openings":[{"type":"door","wall":"west","from":300,"to":360}]}]}
		""";

	static final FakeVision VISION = new FakeVision();

	@TestConfiguration
	static class FakeVisionConfig {
		@Bean
		@Primary
		FloorPlanVisionClient fakeFloorPlanVisionClient() {
			return VISION;
		}
	}

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private ProjectMemberRepository projectMemberRepository;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private FloorPlanScanRepository repository;
	@Autowired
	private FloorPlanScanRecovery recovery;
	@Autowired
	private FloorPlanScanWorker worker;
	@Autowired
	private FloorPlanScanProperties properties;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private AiProperties ai;

	private AppUser owner;
	private AppUser viewer;
	private AppUser outsider;
	private Long projectId;

	@BeforeEach
	void setUp() {
		cleanDatabase();
		VISION.reset();
		owner = completedUser("소유자");
		viewer = completedUser("보는 사람");
		outsider = completedUser("모르는 사람");
		projectId = projectService.createProject(owner.getId(), "성수동 집", null, null,
			UUID.randomUUID().toString()).id();
		projectMemberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
	}

	@AfterEach
	void tearDown() {
		cleanDatabase();
	}

	@Test
	void editorRequestsThenEveryMemberReadsTheLayout() throws Exception {
		VISION.answer(TWO_ROOMS, 1500, 600);

		String location = request(owner, image(2400, 1800, 1))
			.andExpect(status().isAccepted())
			.andExpect(header().exists("Location"))
			.andExpect(jsonPath("$.data.cached").value(false))
			.andReturn().getResponse().getHeader("Location");

		JsonNode done = awaitDone(location, viewer);
		assertThat(done.get("status").asString()).isEqualTo("DONE");
		assertThat(done.at("/layout/rooms/0/name").asString()).isEqualTo("거실");
		assertThat(done.at("/layout/rooms/1/openings/0/type").asString()).isEqualTo("door");
		assertThat(done.at("/layout/scale/mm").asInt()).isEqualTo(900);
		mockMvc.perform(get(location).with(login(outsider))).andExpect(status().isForbidden());

		// 도면은 긴 변 1024px JPEG로 줄여 보냈다.
		BufferedImage sent = ImageIO.read(new ByteArrayInputStream(VISION.lastImage));
		assertThat(Math.max(sent.getWidth(), sent.getHeight())).isEqualTo(1024);
		assertThat(VISION.lastHint).isEmpty();
		Map<String, Object> row = jdbcTemplate.queryForMap(
			"SELECT attempts, input_tokens, output_tokens FROM floor_plan_scan");
		assertThat(((Number) row.get("ATTEMPTS")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("INPUT_TOKENS")).intValue()).isEqualTo(1500);
		assertThat(((Number) row.get("OUTPUT_TOKENS")).intValue()).isEqualTo(600);
	}

	@Test
	void sameImageIsReusedButAskingAgainCallsAiWithTheNote() throws Exception {
		VISION.answer(TWO_ROOMS, 1500, 600);
		byte[] plan = image(800, 600, 2);
		awaitDone(request(owner, plan).andReturn().getResponse().getHeader("Location"), owner);

		// 같은 도면을 다시 올리면 AI를 부르지 않고, 한도도 쓰지 않는다.
		for (int i = 0; i < properties.getDailyLimit() + 1; i++) {
			request(owner, plan)
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.data.status").value("DONE"))
				.andExpect(jsonPath("$.data.cached").value(true));
		}
		assertThat(VISION.calls.get()).isEqualTo(1);

		// 마음에 들지 않아 다시 인식하면 새로 부르고, 요청 문구를 함께 보낸다.
		VISION.answer(TWO_ROOMS, 1500, 600);
		String again = mockMvc.perform(scan(owner, plan).param("fresh", "true").param("hint", " 방이\n하나 더 있어요 "))
			.andExpect(status().isAccepted())
			.andExpect(jsonPath("$.data.cached").value(false))
			.andReturn().getResponse().getHeader("Location");
		awaitDone(again, owner);
		assertThat(VISION.calls.get()).isEqualTo(2);
		assertThat(VISION.lastHint).isEqualTo("방이 하나 더 있어요");

		mockMvc.perform(scan(owner, plan).param("fresh", "true").param("hint", "가".repeat(101)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_SCAN_400_HINT"));
	}

	@Test
	void wrongShapesAreAskedAgainOnceThenFail() throws Exception {
		VISION.answer("{\"plan\":true,\"rooms\":\"many\"}", 1400, 50);
		VISION.answer("not json", 1400, 4000);
		JsonNode failed = awaitDone(request(owner, image(400, 300, 3)).andReturn().getResponse()
			.getHeader("Location"), owner);
		assertThat(failed.get("status").asString()).isEqualTo("FAILED");
		assertThat(failed.get("error").asString()).contains("다시 시도해 주세요");
		assertThat(failed.get("layout").isNull()).isTrue();
		assertThat(jdbcTemplate.queryForObject("SELECT input_tokens FROM floor_plan_scan", Integer.class))
			.isEqualTo(2800);
	}

	@Test
	void slowProviderIsRetriedAndThenReportedAsFailed() throws Exception {
		VISION.fail(() -> new FloorPlanVisionClient.TransientVisionException("timeout"));
		VISION.fail(() -> new FloorPlanVisionClient.TransientVisionException("503"));
		JsonNode failed = awaitDone(request(owner, image(400, 300, 5)).andReturn().getResponse()
			.getHeader("Location"), owner);
		assertThat(failed.get("status").asString()).isEqualTo("FAILED");
		assertThat(failed.get("error").asString()).contains("잠시 후");
		assertThat(VISION.calls.get()).isEqualTo(2);
	}

	@Test
	void rejectsViewersBrokenFilesAndTooManyCalls() throws Exception {
		request(viewer, image(100, 100, 6)).andExpect(status().isForbidden());
		request(outsider, image(100, 100, 6)).andExpect(status().isForbidden());
		request(owner, "not an image".getBytes())
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_SCAN_400"));
		assertThat(count()).isZero();

		for (int i = 0; i < properties.getDailyLimit(); i++) {
			VISION.answer(TWO_ROOMS, 1500, 600);
			awaitDone(request(owner, image(100, 100, 10 + i)).andReturn().getResponse().getHeader("Location"), owner);
		}
		request(owner, image(100, 100, 99))
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_SCAN_429"));
	}

	@Test
	void unfinishedJobsAreFailedSoTheScreenStopsWaiting() throws Exception {
		LocalDateTime old = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(30);
		jdbcTemplate.update("""
			INSERT INTO floor_plan_scan (project_id, requested_by, image_hash, prompt_version, status, cached,
				attempts, created_at, updated_at)
			VALUES (?, ?, ?, 1, 'PROCESSING', FALSE, 1, ?, ?)
			""", projectId, owner.getId(), new byte[32], old, old);
		Long id = jdbcTemplate.queryForObject("SELECT id FROM floor_plan_scan", Long.class);

		recovery.cleanUp();

		assertThat(repository.find(id, projectId).orElseThrow().status()).isEqualTo("FAILED");
		VISION.answer(TWO_ROOMS, 1500, 600);
		worker.run(id, image(10, 10, 7), "");
		assertThat(repository.find(id, projectId).orElseThrow().status()).isEqualTo("FAILED");
		assertThat(VISION.calls.get()).isZero();
	}

	@Test
	void fullQueueIsRejectedRightAway() throws Exception {
		FloorPlanScanService busy = new FloorPlanScanService(projectService, repository, worker, task -> {
			throw new RejectedExecutionException("full");
		}, properties, ai, objectMapper, transactionManager);

		for (int i = 0; i < 4; i++) {
			int seed = i;
			assertThatThrownBy(() -> busy.request(projectId, owner.getId(), image(100, 100, 20 + seed), false, null))
				.isInstanceOf(BusinessException.class)
				.extracting(exception -> ((BusinessException) exception).getErrorCode())
				.isEqualTo(ErrorCode.FLOOR_PLAN_SCAN_BUSY);
		}
		assertThat(repository.countCallsSince(owner.getId(), LocalDateTime.now(ZoneOffset.UTC).minusHours(1))).isZero();
	}

	private MockHttpServletRequestBuilder scan(AppUser user, byte[] content) {
		return post("/api/projects/{projectId}/floor-plan-scans", projectId)
			.with(login(user)).with(csrf())
			.contentType(MediaType.APPLICATION_OCTET_STREAM)
			.content(content);
	}

	private ResultActions request(AppUser user, byte[] content) throws Exception {
		return mockMvc.perform(scan(user, content));
	}

	private JsonNode awaitDone(String location, AppUser user) throws Exception {
		for (int i = 0; i < 200; i++) {
			String body = mockMvc.perform(get(location).with(login(user)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
			JsonNode data = objectMapper.readTree(body).get("data");
			String status = data.get("status").asString();
			if (status.equals("DONE") || status.equals("FAILED")) return data;
			Thread.sleep(20);
		}
		throw new AssertionError("작업이 끝나지 않았습니다: " + location);
	}

	private static byte[] image(int width, int height, int seed) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < width; x += 7) image.setRGB(x, (x * seed) % height, 0x335577 * seed);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private int count() {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM floor_plan_scan", Integer.class);
	}

	private AppUser completedUser(String name) {
		AppUser user = appUserRepository.save(new AppUser(name, name + "@example.com"));
		user.completeSignup(name);
		appUserRepository.completeSignup(user);
		return user;
	}

	private RequestPostProcessor login(AppUser user) {
		return oauth2Login().oauth2User(new NaisaOAuth2User(user.getId(), user.getDisplayName(),
			Map.of("id", "test-" + user.getId()), List.of(new SimpleGrantedAuthority("ROLE_USER"))));
	}

	private void cleanDatabase() {
		jdbcTemplate.update("DELETE FROM floor_plan_scan");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}

	static final class FakeVision implements FloorPlanVisionClient {
		private final Deque<Supplier<Result>> answers = new ArrayDeque<>();
		private final ObjectMapper mapper = new ObjectMapper();
		final AtomicInteger calls = new AtomicInteger();
		volatile byte[] lastImage;
		volatile String lastHint;

		synchronized void reset() {
			answers.clear();
			calls.set(0);
			lastImage = null;
			lastHint = null;
		}

		synchronized void answer(String json, int inputTokens, int outputTokens) {
			answers.add(() -> {
				JsonNode output;
				try {
					output = mapper.readTree(json);
				} catch (RuntimeException exception) {
					output = null;
				}
				return new Result(output, inputTokens, outputTokens);
			});
		}

		synchronized void fail(Supplier<RuntimeException> error) {
			answers.add(() -> {
				throw error.get();
			});
		}

		@Override
		public Result describe(byte[] jpeg, String hint) {
			Supplier<Result> next;
			synchronized (this) {
				calls.incrementAndGet();
				lastImage = jpeg;
				lastHint = hint;
				next = answers.poll();
			}
			if (next == null) throw new IllegalStateException("넣어 둔 답이 없습니다.");
			return next.get();
		}
	}
}
