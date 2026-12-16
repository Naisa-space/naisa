package com.naisa.domain.mibt.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtOnboardingStatus;
import com.naisa.domain.mibt.repository.MibtResultRepository;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.domain.mibt.service.MibtScoringService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.security.NaisaOAuth2User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MibtIntegrationTest {
	@Autowired MockMvc mockMvc;
	@Autowired MibtCatalog catalog;
	@Autowired MibtResultService resultService;
	@Autowired MibtResultRepository resultRepository;
	@Autowired AppUserRepository userRepository;
	@Autowired JdbcTemplate jdbcTemplate;

	private AppUser user;

	@BeforeEach
	void setUp() {
		resultRepository.deleteAll();
		userRepository.deleteAll();
		user = completedUser("검사 사용자");
	}

	@AfterEach
	void tearDown() {
		resultRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void questionApiNeverExposesWeights() throws Exception {
		mockMvc.perform(get("/api/mibt/questions").param("mode", "DETAILED")
				.with(oauth2Login().oauth2User(principal(user))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalCount").value(30))
			.andExpect(jsonPath("$.data.questions[0].options[0].weights").doesNotExist())
			.andExpect(jsonPath("$.data.questions[0].options[0].imageUrl").isNotEmpty());
	}

	@Test
	void detailedThirtyQuestionResultIsPersistedAndBecomesLatest() {
		var submission = resultService.submit(
			user.getId(), MibtMode.DETAILED, "detailed-v1", answers(MibtMode.DETAILED, 0));

		assertThat(submission.result().getMode()).isEqualTo(MibtMode.DETAILED);
		assertThat(resultService.getLatest(user.getId()).getId()).isEqualTo(submission.result().getId());
		assertThat(resultService.getHistory(user.getId())).singleElement()
			.extracting(result -> result.getQuestionVersion())
			.isEqualTo("detailed-v1");
	}

	@Test
	void invalidOrMissingQuestionModeReturnsCommonBadRequest() throws Exception {
		mockMvc.perform(get("/api/mibt/questions").param("mode", "UNKNOWN")
				.with(oauth2Login().oauth2User(principal(user))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));

		mockMvc.perform(get("/api/mibt/questions")
				.with(oauth2Login().oauth2User(principal(user))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
	}

	@Test
	void preservesHistoryAndUpdatesLatestOnRetest() {
		var first = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(0));
		var second = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(1));
		assertThat(resultService.getHistory(user.getId())).hasSize(2);
		assertThat(resultService.getLatest(user.getId()).getId()).isEqualTo(second.result().getId());
		assertThat(userRepository.findById(user.getId()).orElseThrow().getMibtOnboardingStatus())
			.isEqualTo(MibtOnboardingStatus.COMPLETED);
		assertThat(first.result().getId()).isNotEqualTo(second.result().getId());
	}

	@Test
	void persistsNearbyTypesForSubmissionLatestDetailAndHistoryResponses() {
		var submission = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(0));
		List<String> expected = submission.classification().nearbyTypes();

		assertThat(expected).isNotEmpty();
		assertThat(MibtController.ResultResponse.from(submission.result(), catalog).nearbyTypes())
			.isEqualTo(expected);
		assertThat(MibtController.ResultResponse.from(resultService.getLatest(user.getId()), catalog).nearbyTypes())
			.isEqualTo(expected);
		assertThat(MibtController.ResultResponse.from(
			resultService.getOwned(user.getId(), submission.result().getId()), catalog).nearbyTypes())
			.isEqualTo(expected);
		assertThat(MibtController.ResultResponse.from(
			resultService.getHistory(user.getId()).getFirst(), catalog).nearbyTypes())
			.isEqualTo(expected);
	}

	@Test
	void concurrentSubmissionsKeepLatestEqualToFirstHistoryResult() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		try (var executor = Executors.newFixedThreadPool(2)) {
			Future<?> first = executor.submit(() -> submitAfter(start, 0));
			Future<?> second = executor.submit(() -> submitAfter(start, 1));
			start.countDown();
			first.get();
			second.get();
		}

		List<com.naisa.domain.mibt.domain.MibtResult> history = resultService.getHistory(user.getId());
		assertThat(history).hasSize(2);
		assertThat(resultService.getLatest(user.getId()).getId()).isEqualTo(history.getFirst().getId());
	}

	@Test
	void concurrentSubmitAndSkipNeverOverwriteCompletedResult() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		try (var executor = Executors.newFixedThreadPool(2)) {
			Future<?> submit = executor.submit(() -> submitAfter(start, 0));
			Future<?> skip = executor.submit(() -> {
				await(start);
				resultService.skipOnboarding(user.getId());
			});
			start.countDown();
			submit.get();
			skip.get();
		}

		var reloaded = userRepository.findById(user.getId()).orElseThrow();
		assertThat(reloaded.getMibtOnboardingStatus()).isEqualTo(MibtOnboardingStatus.COMPLETED);
		assertThat(reloaded.getLatestMibtResultId()).isEqualTo(resultService.getHistory(user.getId()).getFirst().getId());
	}

	@Test
	void skipCreatesNoResultAndSurvivesReload() {
		resultService.skipOnboarding(user.getId());
		assertThat(resultService.getHistory(user.getId())).isEmpty();
		assertThat(userRepository.findById(user.getId()).orElseThrow().getMibtOnboardingStatus())
			.isEqualTo(MibtOnboardingStatus.SKIPPED);
	}

	@Test
	void skipAfterCompletionKeepsLatestResult() {
		Long resultId = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(0))
			.result().getId();
		resultService.skipOnboarding(user.getId());

		var reloaded = userRepository.findById(user.getId()).orElseThrow();
		assertThat(reloaded.getMibtOnboardingStatus()).isEqualTo(MibtOnboardingStatus.COMPLETED);
		assertThat(reloaded.getLatestMibtResultId()).isEqualTo(resultId);
	}

	@Test
	void resultInsertRollsBackWhenUserStateUpdateFails() {
		jdbcTemplate.execute("ALTER TABLE app_user ADD CONSTRAINT chk_test_mibt_not_completed "
			+ "CHECK (mibt_onboarding_status <> 'COMPLETED')");
		try {
			assertThatThrownBy(() -> resultService.submit(
				user.getId(), MibtMode.QUICK, "quick-v1", answers(0)))
				.isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
			assertThat(resultService.getHistory(user.getId())).isEmpty();
		} finally {
			jdbcTemplate.execute("ALTER TABLE app_user DROP CONSTRAINT chk_test_mibt_not_completed");
		}
	}

	@Test
	void nullAnswerElementReturnsCommonBadRequest() throws Exception {
		mockMvc.perform(post("/api/mibt/results")
				.with(oauth2Login().oauth2User(principal(user))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"mode\":\"QUICK\",\"questionVersion\":\"quick-v1\",\"answers\":[null]}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_400"));
	}

	@Test
	void mibtImageIsPubliclyServedWithoutSpaFallback() throws Exception {
		mockMvc.perform(get("/mibt/images/D01_A.webp"))
			.andExpect(status().isOk())
			.andExpect(result -> assertThat(result.getResponse().getContentType()).isEqualTo("image/webp"));
	}

	@Test
	void missingOptionalLatestSummaryDoesNotFailMemberApi() throws Exception {
		jdbcTemplate.update("UPDATE app_user SET latest_mibt_result_id = ? WHERE id = ?", 999999L, user.getId());
		mockMvc.perform(get("/api/users/me").with(oauth2Login().oauth2User(principal(user))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.latestMibtResult").doesNotExist());
	}

	@Test
	void blocksAccessToAnotherUsersResult() {
		Long resultId = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(0))
			.result().getId();
		AppUser other = completedUser("다른 사용자");
		assertThatThrownBy(() -> resultService.getOwned(other.getId(), resultId))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("권한");
	}

	@Test
	void profileUpdateKeepsLatestMibtSummary() throws Exception {
		Long resultId = resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(0))
			.result().getId();
		mockMvc.perform(put("/api/users/me").with(oauth2Login().oauth2User(principal(user))).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"바뀐 이름\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.latestMibtResult.id").value(resultId))
			.andExpect(jsonPath("$.data.latestMibtResult.type").isNotEmpty());
	}

	private void submitAfter(CountDownLatch start, int optionIndex) {
		await(start);
		resultService.submit(user.getId(), MibtMode.QUICK, "quick-v1", answers(optionIndex));
	}

	private static void await(CountDownLatch latch) {
		try {
			latch.await();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

	private AppUser completedUser(String name) {
		AppUser created = userRepository.save(new AppUser(name, null));
		created.completeSignup(name);
		userRepository.completeSignup(created);
		return userRepository.findById(created.getId()).orElseThrow();
	}

	private List<MibtScoringService.Answer> answers(int optionIndex) {
		return answers(MibtMode.QUICK, optionIndex);
	}

	private List<MibtScoringService.Answer> answers(MibtMode mode, int optionIndex) {
		return catalog.questions(mode).stream()
			.map(question -> new MibtScoringService.Answer(question.id(), question.options().get(optionIndex).id()))
			.toList();
	}

	private NaisaOAuth2User principal(AppUser principalUser) {
		return new NaisaOAuth2User(principalUser.getId(), principalUser.getDisplayName(),
			Map.of("id", "kakao-" + principalUser.getId()),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}
}
