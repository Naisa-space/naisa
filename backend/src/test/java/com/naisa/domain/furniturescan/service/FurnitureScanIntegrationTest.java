package com.naisa.domain.furniturescan.service;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;
import com.naisa.domain.furniturescan.integration.FurnitureVisionClient;
import com.naisa.domain.furniturescan.repository.FurnitureScanRepository;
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
	"naisa.furniture-scan.daily-limit=3",
	"naisa.furniture-scan.retry-backoff=10ms"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FurnitureScanIntegrationTest {

	private static final String SOFA = """
		{"furniture":true,"kind":"sofa","width":2100,"depth":900,"height":850,"tone":"gray","confidence":"high"}
		""";

	/** 가짜 AI. 부를 때마다 넣어 둔 답을 차례로 낸다. */
	static final FakeVision VISION = new FakeVision();

	@TestConfiguration
	static class FakeVisionConfig {
		@Bean
		@Primary
		FurnitureVisionClient fakeVisionClient() {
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
	private FurnitureScanRepository repository;
	@Autowired
	private FurnitureScanRecovery recovery;
	@Autowired
	private FurnitureScanWorker worker;
	@Autowired
	private FurnitureScanProperties properties;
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
	void editorRequestsThenEveryMemberReadsTheResult() throws Exception {
		VISION.answer(SOFA, 95, 40);

		String location = request(owner, image(1600, 1200, 1))
			.andExpect(status().isAccepted())
			.andExpect(header().exists("Location"))
			.andExpect(jsonPath("$.data.cached").value(false))
			.andReturn().getResponse().getHeader("Location");

		JsonNode done = awaitDone(location, viewer);
		assertThat(done.get("status").asString()).isEqualTo("DONE");
		assertThat(done.get("spec")).isEqualTo(objectMapper.readTree(SOFA));
		mockMvc.perform(get(location).with(login(outsider))).andExpect(status().isForbidden());

		// 사진은 긴 변 512px JPEG로 줄여 보냈다.
		BufferedImage sent = ImageIO.read(new java.io.ByteArrayInputStream(VISION.lastImage));
		assertThat(Math.max(sent.getWidth(), sent.getHeight())).isEqualTo(512);
		Map<String, Object> row = jdbcTemplate.queryForMap(
			"SELECT attempts, input_tokens, output_tokens, latency_ms FROM furniture_scan");
		assertThat(((Number) row.get("ATTEMPTS")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("INPUT_TOKENS")).intValue()).isEqualTo(95);
		assertThat(((Number) row.get("OUTPUT_TOKENS")).intValue()).isEqualTo(40);
		assertThat(((Number) row.get("LATENCY_MS")).intValue()).isNotNegative();
	}

	@Test
	void sameImageReusesTheResultWithoutCallingAiOrUsingTheLimit() throws Exception {
		VISION.answer(SOFA, 95, 40);
		byte[] photo = image(800, 600, 2);
		awaitDone(request(owner, photo).andReturn().getResponse().getHeader("Location"), owner);

		for (int i = 0; i < properties.getDailyLimit() + 1; i++) {
			request(owner, photo)
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.data.status").value("DONE"))
				.andExpect(jsonPath("$.data.cached").value(true))
				.andExpect(jsonPath("$.data.spec.kind").value("sofa"));
		}
		assertThat(VISION.calls.get()).isEqualTo(1);
	}

	@Test
	void wrongAnswersAreAskedAgainOnceThenFail() throws Exception {
		// 처음은 형식 오류, 다시 물으면 맞는 답: 토큰은 두 번을 더한다.
		VISION.answer("{\"furniture\":true,\"kind\":\"spaceship\"}", 90, 20);
		VISION.answer(SOFA, 95, 40);
		JsonNode retried = awaitDone(request(owner, image(400, 300, 3)).andReturn().getResponse()
			.getHeader("Location"), owner);
		assertThat(retried.get("status").asString()).isEqualTo("DONE");
		assertThat(jdbcTemplate.queryForObject("SELECT input_tokens FROM furniture_scan", Integer.class))
			.isEqualTo(185);

		// 두 번 다 틀리면 실패로 남고 이유를 알려 준다.
		VISION.answer("{\"furniture\":true,\"kind\":\"sofa\",\"width\":12.5}", 90, 20);
		VISION.answer("not json", 90, 20);
		JsonNode failed = awaitDone(request(owner, image(400, 300, 4)).andReturn().getResponse()
			.getHeader("Location"), owner);
		assertThat(failed.get("status").asString()).isEqualTo("FAILED");
		assertThat(failed.get("error").asString()).contains("다시 찍어");
		assertThat(failed.get("spec").isNull()).isTrue();
		// 실패해도 두 번 쓴 토큰과 걸린 시간은 남긴다.
		Map<String, Object> usage = jdbcTemplate.queryForMap(
			"SELECT input_tokens, output_tokens, latency_ms FROM furniture_scan WHERE status = 'FAILED'");
		assertThat(((Number) usage.get("INPUT_TOKENS")).intValue()).isEqualTo(180);
		assertThat(((Number) usage.get("OUTPUT_TOKENS")).intValue()).isEqualTo(40);
		assertThat(usage.get("LATENCY_MS")).isNotNull();
	}

	@Test
	void slowProviderIsRetriedAndThenReportedAsFailed() throws Exception {
		VISION.fail(() -> new FurnitureVisionClient.TransientVisionException("timeout"));
		VISION.fail(() -> new FurnitureVisionClient.TransientVisionException("503"));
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
			.andExpect(jsonPath("$.error.code").value("FURNITURE_SCAN_400"));
		assertThat(count()).isZero();

		for (int i = 0; i < properties.getDailyLimit(); i++) {
			VISION.answer(SOFA, 95, 40);
			awaitDone(request(owner, image(100, 100, 10 + i)).andReturn().getResponse().getHeader("Location"), owner);
		}
		request(owner, image(100, 100, 99))
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("FURNITURE_SCAN_429"));
	}

	@Test
	void unfinishedJobsAreFailedSoTheScreenStopsWaiting() throws Exception {
		// 서버는 시각을 UTC로 남긴다.
		LocalDateTime old = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(30);
		jdbcTemplate.update("""
			INSERT INTO furniture_scan (project_id, requested_by, image_hash, prompt_version, status, cached,
				attempts, created_at, updated_at)
			VALUES (?, ?, ?, 1, 'PROCESSING', FALSE, 1, ?, ?)
			""", projectId, owner.getId(), new byte[32], old, old);
		Long id = jdbcTemplate.queryForObject("SELECT id FROM furniture_scan", Long.class);

		recovery.cleanUp();

		assertThat(repository.find(id, projectId).orElseThrow().status()).isEqualTo("FAILED");
		// 정리된 뒤 늦게 끝난 작업이 결과를 덮지 않는다.
		VISION.answer(SOFA, 95, 40);
		worker.run(id, image(10, 10, 7));
		assertThat(repository.find(id, projectId).orElseThrow().status()).isEqualTo("FAILED");
		assertThat(VISION.calls.get()).isZero();
	}

	@Test
	void fullQueueIsRejectedRightAway() throws Exception {
		FurnitureScanService busy = new FurnitureScanService(projectService, repository, worker, task -> {
			throw new RejectedExecutionException("full");
		}, properties, ai, objectMapper, transactionManager);

		// 한도(3)보다 많이 거절돼도 AI를 부르지 않았으니 한도를 쓰지 않는다.
		for (int i = 0; i < 4; i++) {
			int seed = i;
			assertThatThrownBy(() -> busy.request(projectId, owner.getId(), image(100, 100, 20 + seed)))
				.isInstanceOf(BusinessException.class)
				.extracting(exception -> ((BusinessException) exception).getErrorCode())
				.isEqualTo(ErrorCode.FURNITURE_SCAN_BUSY);
		}
		assertThat(jdbcTemplate.queryForList("SELECT DISTINCT status FROM furniture_scan", String.class))
			.containsExactly("FAILED");
		assertThat(repository.countCallsSince(owner.getId(), LocalDateTime.now(ZoneOffset.UTC).minusHours(1))).isZero();
	}

	private ResultActions request(AppUser user, byte[] content) throws Exception {
		return mockMvc.perform(post("/api/projects/{projectId}/furniture-scans", projectId)
			.with(login(user)).with(csrf())
			.contentType(MediaType.APPLICATION_OCTET_STREAM)
			.content(content));
	}

	/** 끝날 때까지 다시 묻는다. 화면이 하는 것과 같다. */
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
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM furniture_scan", Integer.class);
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
		jdbcTemplate.update("DELETE FROM furniture_scan");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
	}

	static final class FakeVision implements FurnitureVisionClient {
		private final Deque<Supplier<Result>> answers = new ArrayDeque<>();
		private final ObjectMapper mapper = new ObjectMapper();
		final AtomicInteger calls = new AtomicInteger();
		volatile byte[] lastImage;

		synchronized void reset() {
			answers.clear();
			calls.set(0);
			lastImage = null;
		}

		synchronized void answer(String json, int inputTokens, int outputTokens) {
			answers.add(() -> {
				JsonNode output;
				try {
					output = mapper.readTree(json);
				} catch (RuntimeException exception) {
					output = null; // 실제 클라이언트처럼 JSON이 아니어도 사용량은 돌려준다.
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
		public Result describe(byte[] jpeg) {
			Supplier<Result> next;
			synchronized (this) {
				calls.incrementAndGet();
				lastImage = jpeg;
				next = answers.poll();
			}
			if (next == null) throw new IllegalStateException("넣어 둔 답이 없습니다.");
			return next.get();
		}
	}
}
