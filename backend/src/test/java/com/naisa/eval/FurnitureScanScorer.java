package com.naisa.eval;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 사진 가구 분석 평가 지표. 정답 세트의 사진마다 같은 사진을 여러 번 돌린 결과를 받아 점수를 낸다.
 *
 * <p>RAGAS 같은 RAG 평가 도구는 "찾아온 문서에 근거해 답했는가"(faithfulness, context precision)를 잰다.
 * 이 기능은 검색이 없고 이미지에서 정해진 칸을 고르는 구조화 추출이라, 분류·회귀 지표로 잰다.
 * <ul>
 *   <li>스키마 통과율: 서버 검사(FurnitureSpec.read)를 통과한 답의 비율</li>
 *   <li>종류 정확도, 색 정확도(정확히 같음 / 같은 색 무리)</li>
 *   <li>치수 오차: 폭·깊이·높이의 평균 절대 백분율 오차(MAPE)</li>
 *   <li>일관성: 같은 사진의 모든 회차가 완전히 같은 답을 낸 사진의 비율</li>
 *   <li>토큰·지연: 평균 입력·출력 토큰, 지연 p50·p95</li>
 * </ul>
 */
public final class FurnitureScanScorer {

	/** 비슷해 보여 헷갈려도 3D에서 크게 어색하지 않은 색 무리 */
	static final Map<String, String> TONE_FAMILY = Map.ofEntries(
		Map.entry("white", "light"), Map.entry("ivory", "light"), Map.entry("beige", "light"),
		Map.entry("lightwood", "wood"), Map.entry("wood", "wood"), Map.entry("darkwood", "wood"),
		Map.entry("gray", "gray"), Map.entry("charcoal", "dark"), Map.entry("black", "dark"),
		Map.entry("green", "green"), Map.entry("blue", "blue"), Map.entry("pink", "pink"));

	/** 정답. */
	public record Expected(String name, String kind, int width, int depth, int height, Set<String> tones) {
	}

	/** 한 회차의 답. 형식이 틀렸으면 spec이 null이다. */
	public record Run(Spec spec, int inputTokens, int outputTokens, long latencyMs) {
	}

	/** 일관성은 이 모든 값이 회차마다 같은지로 본다. furniture·confidence도 화면 안내를 바꾸므로 넣는다. */
	public record Spec(boolean furniture, String kind, int width, int depth, int height, String tone,
		String confidence) {
	}

	public record Report(int photos, int runs, double schemaValid, double kindAccuracy, double toneExact,
		double toneFamily, double sizeMape, double consistency, double inputTokens, double outputTokens,
		long latencyP50, long latencyP95) {
	}

	public static Report score(Map<Expected, List<Run>> results) {
		int runs = 0;
		int valid = 0;
		int kindHits = 0;
		int toneHits = 0;
		int familyHits = 0;
		double sizeError = 0;
		int sized = 0;
		int consistent = 0;
		long inputTokens = 0;
		long outputTokens = 0;
		List<Long> latencies = new ArrayList<>();
		for (Map.Entry<Expected, List<Run>> entry : results.entrySet()) {
			Expected expected = entry.getKey();
			List<Run> photoRuns = entry.getValue();
			Spec first = photoRuns.isEmpty() ? null : photoRuns.get(0).spec();
			boolean same = first != null;
			for (Run run : photoRuns) {
				runs++;
				inputTokens += run.inputTokens();
				outputTokens += run.outputTokens();
				latencies.add(run.latencyMs());
				Spec spec = run.spec();
				same &= Objects.equals(spec, first);
				if (spec == null) continue;
				valid++;
				if (spec.kind().equals(expected.kind())) kindHits++;
				if (expected.tones().contains(spec.tone())) toneHits++;
				if (expected.tones().stream().anyMatch(tone -> sameFamily(tone, spec.tone()))) familyHits++;
				// 종류가 맞을 때만 치수를 비교한다. 소파를 의자로 읽고 의자 치수를 낸 것은 치수 문제가 아니다.
				if (spec.kind().equals(expected.kind())) {
					sizeError += relative(spec.width(), expected.width()) + relative(spec.depth(), expected.depth())
						+ relative(spec.height(), expected.height());
					sized += 3;
				}
			}
			if (same) consistent++;
		}
		Collections.sort(latencies);
		return new Report(results.size(), runs, ratio(valid, runs), ratio(kindHits, valid), ratio(toneHits, valid),
			ratio(familyHits, valid), sized == 0 ? Double.NaN : sizeError / sized, ratio(consistent, results.size()),
			runs == 0 ? 0 : (double) inputTokens / runs, runs == 0 ? 0 : (double) outputTokens / runs,
			percentile(latencies, 0.5), percentile(latencies, 0.95));
	}

	/** 사람이 읽을 표(Markdown) */
	public static String markdown(Report report) {
		return """
			| 지표 | 값 |
			| --- | --- |
			| 사진 / 회차 | %d / %d |
			| 스키마 통과율 | %.1f%% |
			| 종류 정확도 | %.1f%% |
			| 색 정확도(같음 / 같은 무리) | %.1f%% / %.1f%% |
			| 치수 오차(MAPE, 종류가 맞은 답) | %.1f%% |
			| 일관성(모든 회차가 같은 답) | %.1f%% |
			| 평균 토큰(입력 / 출력) | %.0f / %.0f |
			| 지연 p50 / p95 | %dms / %dms |
			""".formatted(report.photos(), report.runs(), report.schemaValid() * 100, report.kindAccuracy() * 100,
			report.toneExact() * 100, report.toneFamily() * 100, report.sizeMape() * 100, report.consistency() * 100,
			report.inputTokens(), report.outputTokens(), report.latencyP50(), report.latencyP95());
	}

	private static boolean sameFamily(String a, String b) {
		return Objects.equals(TONE_FAMILY.get(a), TONE_FAMILY.get(b));
	}

	private static double relative(int actual, int expected) {
		return Math.abs(actual - expected) / (double) expected;
	}

	private static double ratio(int part, int whole) {
		return whole == 0 ? 0 : (double) part / whole;
	}

	private static long percentile(List<Long> sorted, double ratio) {
		if (sorted.isEmpty()) return 0;
		return sorted.get(Math.min(sorted.size() - 1, (int) Math.ceil(sorted.size() * ratio) - 1));
	}

	private FurnitureScanScorer() {
	}
}
