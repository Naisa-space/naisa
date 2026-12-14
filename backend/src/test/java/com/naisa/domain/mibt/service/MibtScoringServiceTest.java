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
		assertThat(first.primaryType()).isEqualTo(first.tiedTypes().getFirst());
	}

	@Test
	void resolvesTopTieByTypeIdAndPreservesTiedTypes() {
		Map<String, Integer> scores = new LinkedHashMap<>();
		catalog.typeIds().forEach(id -> scores.put(id, 0));
		scores.put("M12", 5);
		scores.put("M03", 5);
		var result = classificationService.classify(new MibtScoringService.ScoreCard(scores, 10));
		assertThat(result.primaryType()).isEqualTo("M03");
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

	private List<MibtScoringService.Answer> answers(MibtMode mode, int optionIndex) {
		return catalog.questions(mode).stream()
			.map(question -> new MibtScoringService.Answer(question.id(), question.options().get(optionIndex).id()))
			.toList();
	}
}
