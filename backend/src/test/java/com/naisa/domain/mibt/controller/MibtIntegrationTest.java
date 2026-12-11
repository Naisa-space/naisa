package com.naisa.domain.mibt.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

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
	void skipCreatesNoResultAndSurvivesReload() {
		resultService.skipOnboarding(user.getId());
		assertThat(resultService.getHistory(user.getId())).isEmpty();
		assertThat(userRepository.findById(user.getId()).orElseThrow().getMibtOnboardingStatus())
			.isEqualTo(MibtOnboardingStatus.SKIPPED);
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

	private AppUser completedUser(String name) {
		AppUser created = userRepository.save(new AppUser(name, null));
		created.completeSignup(name);
		userRepository.completeSignup(created);
		return userRepository.findById(created.getId()).orElseThrow();
	}

	private List<MibtScoringService.Answer> answers(int optionIndex) {
		return catalog.questions(MibtMode.QUICK).stream()
			.map(question -> new MibtScoringService.Answer(question.id(), question.options().get(optionIndex).id()))
			.toList();
	}

	private NaisaOAuth2User principal(AppUser principalUser) {
		return new NaisaOAuth2User(principalUser.getId(), principalUser.getDisplayName(),
			Map.of("id", "kakao-" + principalUser.getId()),
			List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}
}
