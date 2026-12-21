package com.naisa.domain.mibt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.global.exception.BusinessException;

@SpringBootTest
@ActiveProfiles("test")
class MibtScoringServiceTest {
	@Autowired MibtCatalog catalog;
	@Autowired MibtScoringService scoringService;
	@Autowired MibtClassificationService classificationService;

	@Test
	void scoresValidQuickAnswersDeterministically() {
		var answers = answers(MibtMode.QUICK, 0);
		var first = classificationService.classify(
			scoringService.score(MibtMode.QUICK, "quick-v1", answers));
		var second = classificationService.classify(
			scoringService.score(MibtMode.QUICK, "quick-v1", answers));
		assertThat(first).isEqualTo(second);
		assertThat(first.primaryType()).isEqualTo(first.tiedTypes().size() == 1 ? first.tiedTypes().getFirst() : null);
	}

	@Test
	void preservesJointRepresentativesWithoutPickingOne() {
		Map<String, Integer> scores = new LinkedHashMap<>();
		catalog.typeIds().forEach(id -> scores.put(id, 0));
		scores.put("M12", 5);
		scores.put("M03", 5);
		var result = classificationService.classify(new MibtScoringService.ScoreCard(scores, 10));
		assertThat(result.primaryType()).isNull();
		assertThat(result.tiedTypes()).containsExactly("M03", "M12");
	}

	@Test
	void rejectsMissingDuplicateForeignOptionAndWrongVersion() {
		var answers = answers(MibtMode.QUICK, 0);
		assertThatThrownBy(() -> scoringService.score(MibtMode.QUICK, "quick-v1",
			answers.subList(0, answers.size() - 1))).isInstanceOf(BusinessException.class);
		var duplicate = answers.stream().map(answer -> new MibtScoringService.Answer(
			answer.questionId(), answer.optionId())).toList();
		duplicate = new java.util.ArrayList<>(duplicate);
		duplicate.set(1, duplicate.getFirst());
		List<MibtScoringService.Answer> duplicatedAnswers = duplicate;
		assertThatThrownBy(() -> scoringService.score(MibtMode.QUICK, "quick-v1", duplicatedAnswers))
			.isInstanceOf(BusinessException.class);
		var foreign = new java.util.ArrayList<>(answers);
		foreign.set(0, new MibtScoringService.Answer("Q01", "Q02_A"));
		assertThatThrownBy(() -> scoringService.score(MibtMode.QUICK, "quick-v1", foreign))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> scoringService.score(MibtMode.QUICK, "detailed-v1", answers))
			.isInstanceOf(BusinessException.class);
	}

	@Test
	void allTwelveTypesHaveDistinctSoleWinningPathsInBothModes() {
		for (MibtMode mode : MibtMode.values()) {
			for (String id : catalog.typeIds()) {
				var path = catalog.questions(mode).stream().map(question -> {
					var option = question.options().stream().filter(o -> o.weights().containsKey(id))
						.findFirst().orElseThrow();
					return new MibtScoringService.Answer(question.id(), option.id());
				}).toList();
				var card = scoringService.score(mode, mode.getActiveQuestionVersion(), path);
				var result = classificationService.classify(card);
				assertThat(result.tiedTypes()).as(mode + " " + id).containsExactly(id);
				assertThat(result.percentages().get(id)).isEqualByComparingTo("100.00");
				assertThat(card.maximumScores().values()).allMatch(value -> value == path.size());
			}
		}
	}

	@Test
	void normalizesUsingEachTypesMaximumInsteadOfQuestionCountOrTotal() {
		var result = classificationService.classify(new MibtScoringService.ScoreCard(
			Map.of("M01", 3, "M02", 4, "M03", 1), Map.of("M01", 5, "M02", 8, "M03", 2)));
		assertThat(result.primaryType()).isEqualTo("M01");
		assertThat(result.percentages().get("M01")).isEqualByComparingTo("60");
		assertThat(result.nearbyTypes()).containsExactly("M02", "M03");
	}

	@Test
	void nearbyThresholdIsInclusiveAndRoundingDoesNotCreateTies() {
		var result = classificationService.classify(new MibtScoringService.ScoreCard(
			Map.of("M01", 20, "M02", 17, "M03", 16), 30));
		assertThat(result.nearbyTypes()).containsExactly("M02");
		var rounded = classificationService.classify(new MibtScoringService.ScoreCard(
			Map.of("M01", 6667, "M02", 6666), 1000000));
		assertThat(rounded.tiedTypes()).containsExactly("M01");
	}

	@Test
	void weightsAreSummedFromTheAttachedV2OptionsAndAnswerOrderDoesNotMatter() {
		var path = answers(MibtMode.DETAILED, 0);
		var card = scoringService.score(MibtMode.DETAILED, "detailed-v2", path);
		for (String type : catalog.typeIds()) {
			int expected = catalog.questions(MibtMode.DETAILED).stream()
				.mapToInt(q -> q.options().getFirst().weights().getOrDefault(type, 0)).sum();
			assertThat(card.scores().get(type)).isEqualTo(expected);
		}
		var reversed = new java.util.ArrayList<>(path);
		java.util.Collections.reverse(reversed);
		assertThat(scoringService.score(MibtMode.DETAILED, "detailed-v2", reversed)).isEqualTo(card);
	}

	@Test
	void eachQuestionExposesEveryTypeExactlyOnceAndMapsImagesByOptionId() {
		int images = 0;
		for (MibtMode mode : MibtMode.values()) {
			for (var question : catalog.questions(mode)) {
				assertThat(question.options().stream().flatMap(o -> o.weights().keySet().stream()).toList())
					.containsExactlyInAnyOrderElementsOf(catalog.typeIds());
				for (var option : question.options()) {
					if (question.mode() == com.naisa.domain.mibt.domain.MibtQuestion.DisplayMode.IMAGE) {
						images++;
						assertThat(option.image()).isEqualTo("images/" + option.id() + ".webp");
						assertThat(new org.springframework.core.io.ClassPathResource(
							"static/mibt/images/v2/" + option.id() + ".webp").exists()).isTrue();
					} else {
						assertThat(option.image()).isNull();
					}
				}
			}
		}
		assertThat(images).isEqualTo(72);
		catalog.typeIds().forEach(id -> assertThat(new org.springframework.core.io.ClassPathResource(
			"static/mibt/images/v2/" + id + ".webp").exists()).isTrue());
	}

	@Test
	void rejectsStaleDetailedVersionAndCrossModeQuestionsAndOptions() {
		var detailed = new java.util.ArrayList<>(answers(MibtMode.DETAILED, 0));
		assertThatThrownBy(() -> scoringService.score(MibtMode.DETAILED, "detailed-v1", detailed))
			.isInstanceOf(BusinessException.class);
		detailed.set(0, new MibtScoringService.Answer("D01", "Q01_A"));
		assertThatThrownBy(() -> scoringService.score(MibtMode.DETAILED, "detailed-v2", detailed))
			.isInstanceOf(BusinessException.class);
		detailed.set(0, new MibtScoringService.Answer("Q01", "Q01_A"));
		assertThatThrownBy(() -> scoringService.score(MibtMode.DETAILED, "detailed-v2", detailed))
			.isInstanceOf(BusinessException.class);
	}

	private List<MibtScoringService.Answer> answers(MibtMode mode, int optionIndex) {
		return catalog.questions(mode).stream()
			.map(question -> new MibtScoringService.Answer(question.id(), question.options().get(optionIndex).id()))
			.toList();
	}
}
