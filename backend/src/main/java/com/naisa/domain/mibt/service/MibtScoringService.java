package com.naisa.domain.mibt.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtQuestion;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MibtScoringService {
	private final MibtCatalog catalog;

	public ScoreCard score(MibtMode mode, String questionVersion, List<Answer> answers) {
		if (mode == null || !mode.getActiveQuestionVersion().equals(questionVersion) || answers == null) {
			throw invalid();
		}
		List<MibtQuestion> questions = catalog.questions(mode);
		if (answers.size() != questions.size()) {
			throw invalid();
		}

		Map<String, String> selectedByQuestion = new HashMap<>();
		for (Answer answer : answers) {
			if (answer == null || answer.questionId() == null || answer.optionId() == null
				|| selectedByQuestion.putIfAbsent(answer.questionId(), answer.optionId()) != null) {
				throw invalid();
			}
		}

		Map<String, Integer> scores = new LinkedHashMap<>();
		catalog.typeIds().forEach(type -> scores.put(type, 0));
		Set<String> expectedQuestions = new HashSet<>();
		for (MibtQuestion question : questions) {
			expectedQuestions.add(question.id());
			String selectedId = selectedByQuestion.get(question.id());
			MibtQuestion.Option option = question.options().stream()
				.filter(candidate -> candidate.id().equals(selectedId))
				.findFirst().orElseThrow(MibtScoringService::invalid);
			option.weights().forEach((type, weight) -> scores.compute(type, (key, value) -> value + weight));
		}
		if (!selectedByQuestion.keySet().equals(expectedQuestions)) {
			throw invalid();
		}
		Map<String, Integer> maximumScores = new LinkedHashMap<>();
		catalog.typeIds().forEach(type -> maximumScores.put(type, questions.stream()
			.mapToInt(question -> question.options().stream()
				.mapToInt(option -> option.weights().getOrDefault(type, 0)).max().orElse(0)).sum()));
		return new ScoreCard(Map.copyOf(scores), Map.copyOf(maximumScores));
	}

	private static BusinessException invalid() {
		return new BusinessException(ErrorCode.MIBT_INVALID_RESPONSE);
	}

	public record Answer(String questionId, String optionId) {
	}

	public record ScoreCard(Map<String, Integer> scores, Map<String, Integer> maximumScores) {
		public ScoreCard(Map<String, Integer> scores, int questionCount) {
			this(scores, scores.keySet().stream().collect(java.util.stream.Collectors.toMap(
				id -> id, id -> questionCount)));
		}
	}
}
