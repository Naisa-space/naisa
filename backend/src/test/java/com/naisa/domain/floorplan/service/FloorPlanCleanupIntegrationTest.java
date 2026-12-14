package com.naisa.domain.floorplan.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

@SpringBootTest
@ActiveProfiles("test")
class FloorPlanCleanupIntegrationTest {

	@Autowired
	private FloorPlanCleanupService cleanupService;
	@Autowired
	private FloorPlanImageService imageService;
	@Autowired
	private ProjectService projectService;
	@Autowired
	private WorkspaceDocumentRepository documentRepository;
	@Autowired
	private AppUserRepository appUserRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Autowired
	private TransactionTemplate transaction;
	@Value("${naisa.storage.local-dir}")
	private String storageDirectory;

	private AppUser owner;
	private Long projectId;

	@BeforeEach
	void setUp() throws IOException {
		cleanDatabase();
		owner = appUserRepository.save(new AppUser("소유자", "owner@example.com"));
		owner.completeSignup("소유자");
		appUserRepository.completeSignup(owner);
		projectId = projectService.createProject(owner.getId(), "성수동 집", null, null,
			UUID.randomUUID().toString()).id();
	}

	@AfterEach
	void tearDown() throws IOException {
		cleanDatabase();
	}

	@Test
	void deletesOnlyOldImagesThatNothingPointsTo() throws Exception {
		String inPage = upload(1);
		String inVersion = upload(2);
		String unused = upload(3);
		String fresh = upload(4);
		// 지금 페이지는 대문자로 저장된 ID를 가리켜도 같은 이미지로 본다.
		documentRepository.insertIfAbsent(projectId, pages(inPage.toUpperCase()), now());
		saveVersion(pages(inVersion));
		LocalDateTime later = now().plusHours(25);
		jdbcTemplate.update("UPDATE floor_plan_image SET created_at = ? WHERE image_id = ?", now().plusHours(2), fresh);

		assertThat(cleanupService.cleanUp(later)).isEqualTo(1);

		assertThat(imageIds()).doesNotContain(unused).containsExactlyInAnyOrder(inPage, inVersion, fresh);
		assertThat(count("file_asset")).isEqualTo(3);
		assertThat(storedFiles()).hasSize(3);
		// 이미 지운 이미지는 다시 지우지 않는다.
		assertThat(cleanupService.cleanUp(later)).isZero();
	}

	@Test
	void waitsForAnEditThatPointsToTheImageAgain() throws Exception {
		String restored = upload(1);
		documentRepository.insertIfAbsent(projectId, "[]", now());
		CountDownLatch editing = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		// 편집처럼 배치 문서를 잠근 채, 예전 평면도를 다시 가리키게 저장하고 아직 커밋하지 않는다.
		CompletableFuture<Void> edit = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(status -> {
			documentRepository.findForUpdate(projectId).orElseThrow();
			documentRepository.update(projectId, 1, pages(restored), now());
			editing.countDown();
			await(release);
		}));
		CompletableFuture<Integer> cleanup;
		try {
			assertThat(editing.await(5, TimeUnit.SECONDS)).isTrue();
			cleanup = CompletableFuture.supplyAsync(() -> cleanupService.cleanUp(now().plusHours(25)));
			Thread.sleep(300);
			assertThat(cleanup).as("편집이 끝날 때까지 기다린다").isNotDone();
		}
		finally {
			// 실패해도 잠금을 풀어야 다음 테스트가 멈추지 않는다.
			release.countDown();
			edit.get(5, TimeUnit.SECONDS);
		}

		assertThat(cleanup.get(5, TimeUnit.SECONDS)).isZero();
		assertThat(imageIds()).containsExactly(restored);
		assertThat(storedFiles()).hasSize(1);
	}

	@Test
	void keepsImagesUploadedWithinADayEvenIfUnused() throws Exception {
		String justUploaded = upload(1);

		assertThat(cleanupService.cleanUp(now().plusHours(23))).isZero();
		assertThat(imageIds()).containsExactly(justUploaded);
		assertThat(cleanupService.cleanUp(now().plusHours(25))).isEqualTo(1);
		assertThat(imageIds()).isEmpty();
		assertThat(storedFiles()).isEmpty();
	}

	@Test
	void stillDeletesRowWhenFileIsAlreadyGone() throws Exception {
		upload(1);
		for (Path file : storedFiles()) {
			Files.delete(file);
		}

		assertThat(cleanupService.cleanUp(now().plusHours(25))).isEqualTo(1);
		assertThat(count("floor_plan_image")).isZero();
		assertThat(count("file_asset")).isZero();
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(exception);
		}
	}

	private String upload(int seed) throws IOException {
		String id = UUID.randomUUID().toString();
		imageService.upload(projectId, owner.getId(), id, image(seed));
		return id;
	}

	private void saveVersion(String pages) {
		jdbcTemplate.update("""
			INSERT INTO layout_version (project_id, version_no, name, through_seq, saved_by, page_count, pages, created_at)
			VALUES (?, 1, NULL, 0, ?, 1, ?, ?)
			""", projectId, owner.getId(), pages, now());
	}

	private static String pages(String imageId) {
		return """
			[{"id":"page-1","name":"페이지 1","wallpaper":"ivory",
			"floorPlan":{"imageId":"%s","width":8000,"depth":6000},"rooms":[],"furniture":[]}]
			""".formatted(imageId);
	}

	private static byte[] image(int seed) throws IOException {
		BufferedImage image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, seed);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}

	private List<String> imageIds() {
		return jdbcTemplate.queryForList("SELECT image_id FROM floor_plan_image", String.class);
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

	private void cleanDatabase() throws IOException {
		jdbcTemplate.update("DELETE FROM layout_version");
		jdbcTemplate.update("DELETE FROM workspace_document");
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
