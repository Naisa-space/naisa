package com.naisa.domain.floorplan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectMemberRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FloorPlanImageIntegrationTest {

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
	@Value("${naisa.storage.local-dir}")
	private String storageDirectory;

	private AppUser owner;
	private AppUser viewer;
	private AppUser outsider;
	private Long projectId;

	@BeforeEach
	void setUp() throws IOException {
		cleanDatabase();
		owner = completedUser("소유자");
		viewer = completedUser("보는 사람");
		outsider = completedUser("모르는 사람");
		projectId = projectService.createProject(owner.getId(), "성수동 집", null, null,
			UUID.randomUUID().toString()).id();
		projectMemberRepository.insert(projectId, viewer.getId(), ProjectRole.VIEWER);
	}

	@AfterEach
	void tearDown() throws IOException {
		cleanDatabase();
	}

	@Test
	void membersDownloadWhatEditorsUploaded() throws Exception {
		byte[] png = image(40, 30, "png");
		String id = UUID.randomUUID().toString();

		upload(owner, id, png, MediaType.IMAGE_PNG)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.imageId").value(id))
			.andExpect(jsonPath("$.data.mimeType").value("image/png"))
			.andExpect(jsonPath("$.data.sizeBytes").value(png.length))
			.andExpect(jsonPath("$.data.width").value(40))
			.andExpect(jsonPath("$.data.height").value(30));

		String etag = mockMvc.perform(get(url(id)).with(login(viewer)))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.IMAGE_PNG))
			.andExpect(content().bytes(png))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, private"))
			.andReturn().getResponse().getHeader(HttpHeaders.ETAG);
		mockMvc.perform(get(url(id)).with(login(owner)).header(HttpHeaders.IF_NONE_MATCH, etag))
			.andExpect(status().isNotModified());
		// 같은 브라우저에서 계정을 바꿔 캐시를 다시 확인해도, 참여자가 아니면 304가 아니라 403이다.
		mockMvc.perform(get(url(id)).with(login(outsider)).header(HttpHeaders.IF_NONE_MATCH, etag))
			.andExpect(status().isForbidden());

		// 형식은 Content-Type이 아니라 내용으로 판단한다.
		byte[] jpeg = image(20, 10, "jpg");
		upload(owner, UUID.randomUUID().toString(), jpeg, MediaType.APPLICATION_OCTET_STREAM)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.mimeType").value("image/jpeg"));
		assertThat(storedFiles()).hasSize(2);
	}

	@Test
	void retryingSameImageStoresOnceButDifferentImageConflicts() throws Exception {
		byte[] png = image(40, 30, "png");
		String id = UUID.randomUUID().toString();
		upload(owner, id, png, MediaType.IMAGE_PNG).andExpect(status().isOk());
		upload(owner, id.toUpperCase(), png, MediaType.IMAGE_PNG).andExpect(status().isOk());

		upload(owner, id, image(41, 30, "png"), MediaType.IMAGE_PNG)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_409"));
		assertThat(count("file_asset")).isEqualTo(1);
		assertThat(storedFiles()).hasSize(1);
	}

	@Test
	void concurrentRetriesKeepOneFile() throws Exception {
		byte[] png = image(40, 30, "png");
		String id = UUID.randomUUID().toString();
		ExecutorService executor = Executors.newFixedThreadPool(6);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> results = new ArrayList<>();
		for (int index = 0; index < 6; index++) {
			results.add(executor.submit(() -> {
				start.await();
				return upload(owner, id, png, MediaType.IMAGE_PNG).andReturn().getResponse().getStatus();
			}));
		}
		start.countDown();
		for (Future<Integer> result : results) {
			assertThat(result.get()).isEqualTo(200);
		}
		executor.shutdown();

		assertThat(count("file_asset")).isEqualTo(1);
		// 늦게 기록하려던 요청은 자기가 쓴 파일을 지운다.
		assertThat(storedFiles()).hasSize(1);
	}

	@Test
	void rejectsFilesThatAreNotUsableImages() throws Exception {
		byte[] png = image(40, 30, "png");
		expectInvalid("텍스트".getBytes(), "FLOOR_PLAN_400");
		expectInvalid(image(40, 30, "gif"), "FLOOR_PLAN_400");
		// 내려받다 끊긴 파일
		expectInvalid(Arrays.copyOf(png, png.length / 2), "FLOOR_PLAN_400");
		expectInvalid(new byte[0], "FLOOR_PLAN_400");
		expectInvalid(image(10_001, 1, "png"), "FLOOR_PLAN_400");

		byte[] tooLarge = Arrays.copyOf(png, 10 * 1024 * 1024 + 1);
		upload(owner, UUID.randomUUID().toString(), tooLarge, MediaType.IMAGE_PNG)
			.andExpect(status().isContentTooLarge())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_413"));
		assertThat(count("file_asset")).isZero();
		assertThat(storedFiles()).isEmpty();
	}

	@Test
	void onlyEditorsUploadAndOnlyMembersDownload() throws Exception {
		byte[] png = image(40, 30, "png");
		String id = UUID.randomUUID().toString();
		upload(viewer, id, png, MediaType.IMAGE_PNG)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PROJECT_403"));
		upload(owner, id, png, MediaType.IMAGE_PNG).andExpect(status().isOk());

		mockMvc.perform(get(url(id)).with(login(outsider))).andExpect(status().isForbidden());
		mockMvc.perform(get(url("not-a-uuid")).with(login(owner)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("FLOOR_PLAN_404"));

		// 다른 프로젝트의 이미지 ID로는 받을 수 없다.
		Long other = projectService.createProject(outsider.getId(), "다른 집", null, null,
			UUID.randomUUID().toString()).id();
		mockMvc.perform(get("/api/projects/{projectId}/floor-plan-images/{imageId}", other, id)
				.with(login(outsider)))
			.andExpect(status().isNotFound());
	}

	@Test
	void reportsMissingFileInStorage() throws Exception {
		String id = UUID.randomUUID().toString();
		upload(owner, id, image(40, 30, "png"), MediaType.IMAGE_PNG).andExpect(status().isOk());
		for (Path file : storedFiles()) {
			Files.delete(file);
		}
		mockMvc.perform(get(url(id)).with(login(owner)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.message").value("평면도 이미지 파일이 없습니다. 평면도를 다시 등록해 주세요."));
	}

	private void expectInvalid(byte[] content, String code) throws Exception {
		upload(owner, UUID.randomUUID().toString(), content, MediaType.IMAGE_PNG)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value(code));
	}

	private ResultActions upload(AppUser user, String imageId, byte[] content, MediaType type) throws Exception {
		return mockMvc.perform(put(url(imageId)).with(login(user)).with(csrf()).contentType(type).content(content));
	}

	private String url(String imageId) {
		return "/api/projects/" + projectId + "/floor-plan-images/" + imageId;
	}

	private static byte[] image(int width, int height, String format) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, width * 7 + height);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, format, output);
		return output.toByteArray();
	}

	private int count(String table) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
	}

	private List<Path> storedFiles() throws IOException {
		Path root = Path.of(storageDirectory);
		if (!Files.exists(root)) {
			return List.of();
		}
		try (Stream<Path> files = Files.walk(root)) {
			return files.filter(Files::isRegularFile).toList();
		}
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

	private void cleanDatabase() throws IOException {
		jdbcTemplate.update("DELETE FROM floor_plan_image");
		jdbcTemplate.update("DELETE FROM file_asset");
		jdbcTemplate.update("DELETE FROM project_member");
		jdbcTemplate.update("DELETE FROM move_project");
		jdbcTemplate.update("DELETE FROM oauth_identity");
		jdbcTemplate.update("DELETE FROM app_user");
		Path root = Path.of(storageDirectory);
		if (Files.exists(root)) {
			try (Stream<Path> files = Files.walk(root)) {
				for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
					Files.delete(path);
				}
			}
		}
	}
}
