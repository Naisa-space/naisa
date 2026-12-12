package com.naisa.domain.mibt.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class MibtClassificationService {

	public Classification classify(MibtScoringService.ScoreCard scoreCard) {
		List<Map.Entry<String, Integer>> ranked = scoreCard.scores().entrySet().stream()
			.sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
				.thenComparing(Map.Entry.comparingByKey()))
			.toList();
		int topScore = ranked.getFirst().getValue();
		List<String> tiedTypes = ranked.stream()
			.filter(entry -> entry.getValue() == topScore)
			.map(Map.Entry::getKey)
			.sorted()
			.toList();
		List<String> nearbyTypes = ranked.stream()
			.filter(entry -> entry.getValue() < topScore)
			.filter(entry -> percentage(topScore - entry.getValue(), scoreCard.questionCount())
				.compareTo(BigDecimal.TEN) <= 0)
			.map(Map.Entry::getKey)
			.toList();
		Map<String, BigDecimal> percentages = new LinkedHashMap<>();
		ranked.forEach(entry -> percentages.put(entry.getKey(),
			percentage(entry.getValue(), scoreCard.questionCount())));
		return new Classification(tiedTypes.getFirst(), tiedTypes, nearbyTypes, Map.copyOf(percentages));
	}

	private static BigDecimal percentage(int score, int questionCount) {
		return BigDecimal.valueOf(score)
			.multiply(BigDecimal.valueOf(100))
			.divide(BigDecimal.valueOf(questionCount), 2, RoundingMode.HALF_UP);
	}

	public record Classification(String primaryType, List<String> tiedTypes,
		List<String> nearbyTypes, Map<String, BigDecimal> percentages) {
	}
}
