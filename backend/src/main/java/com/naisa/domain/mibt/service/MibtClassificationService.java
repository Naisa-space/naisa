package com.naisa.domain.mibt.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class MibtClassificationService {

	public Classification classify(MibtScoringService.ScoreCard card) {
		// Compare fractions before rounding, so display precision cannot create a false tie.
		List<String> ranked = card.scores().keySet().stream().sorted((left, right) -> {
			int comparison = compare(card, right, left);
			return comparison == 0 ? left.compareTo(right) : comparison;
		}).toList();
		String top = ranked.getFirst();
		List<String> tied = ranked.stream().filter(id -> compare(card, id, top) == 0).sorted().toList();
		List<String> nearby = ranked.stream().filter(id -> compare(card, id, top) < 0)
			.filter(id -> withinTenPoints(card, top, id)).toList();
		Map<String, BigDecimal> percentages = new LinkedHashMap<>();
		ranked.forEach(id -> percentages.put(id, BigDecimal.valueOf(card.scores().get(id))
			.multiply(BigDecimal.valueOf(100))
			.divide(BigDecimal.valueOf(denominator(card, id)), 2, RoundingMode.HALF_UP)));
		return new Classification(tied.size() == 1 ? top : null, tied, nearby,
			java.util.Collections.unmodifiableMap(percentages));
	}

	private static int denominator(MibtScoringService.ScoreCard card, String id) {
		return Math.max(1, card.maximumScores().get(id));
	}

	private static int compare(MibtScoringService.ScoreCard card, String left, String right) {
		return Long.compare((long) card.scores().get(left) * denominator(card, right),
			(long) card.scores().get(right) * denominator(card, left));
	}

	private static boolean withinTenPoints(MibtScoringService.ScoreCard card, String top, String id) {
		long difference = (long) card.scores().get(top) * denominator(card, id)
			- (long) card.scores().get(id) * denominator(card, top);
		return difference * 100 <= 10L * denominator(card, top) * denominator(card, id);
	}

	public record Classification(String primaryType, List<String> tiedTypes,
		List<String> nearbyTypes, Map<String, BigDecimal> percentages) {
	}
}
