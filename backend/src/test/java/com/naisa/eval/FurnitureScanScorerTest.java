package com.naisa.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.naisa.eval.FurnitureScanScorer.Expected;
import com.naisa.eval.FurnitureScanScorer.Report;
import com.naisa.eval.FurnitureScanScorer.Run;
import com.naisa.eval.FurnitureScanScorer.Spec;

/** 평가 지표 계산이 맞는지 기록한 답으로 확인한다. 실제 AI는 부르지 않는다. */
class FurnitureScanScorerTest {

	@Test
	void scoresAccuracyConsistencyAndCost() {
		Expected sofa = new Expected("회색 소파", "sofa", 2000, 900, 800, Set.of("gray"));
		Expected desk = new Expected("나무 책상", "desk", 1200, 600, 700, Set.of("wood", "lightwood"));
		Map<Expected, List<Run>> results = new LinkedHashMap<>();
		Spec sofaAnswer = new Spec(true, "sofa", 2200, 900, 800, "gray", "high");
		results.put(sofa, List.of(new Run(sofaAnswer, 900, 30, 1000), new Run(sofaAnswer, 900, 30, 1200)));
		results.put(desk, List.of(
			new Run(new Spec(true, "desk", 1200, 600, 700, "darkwood", "high"), 910, 32, 1500),
			new Run(null, 905, 40, 3000)));

		Report report = FurnitureScanScorer.score(results);

		assertThat(report.runs()).isEqualTo(4);
		assertThat(report.schemaValid()).isEqualTo(0.75);
		assertThat(report.kindAccuracy()).isEqualTo(1.0);
		// 소파 2번 맞고 책상 짙은 나무는 같은 무리(나무)라 무리로만 맞다.
		assertThat(report.toneExact()).isCloseTo(2 / 3.0, within(1e-9));
		assertThat(report.toneFamily()).isEqualTo(1.0);
		// 소파 폭 10% 오차가 두 번, 나머지는 0: 9칸 중 0.2
		assertThat(report.sizeMape()).isCloseTo(0.2 / 9, within(1e-9));
		// 책상은 두 번째 답이 형식 오류라 일관되지 않다.
		assertThat(report.consistency()).isEqualTo(0.5);
		assertThat(report.inputTokens()).isEqualTo(903.75);
		assertThat(report.latencyP50()).isEqualTo(1200);
		assertThat(report.latencyP95()).isEqualTo(3000);
		assertThat(FurnitureScanScorer.markdown(report)).contains("| 스키마 통과율 | 75.0% |");
	}

	@Test
	void answersThatOnlyDisagreeOnFurnitureOrConfidenceAreNotConsistent() {
		Expected sofa = new Expected("회색 소파", "sofa", 2000, 900, 800, Set.of("gray"));
		Spec sure = new Spec(true, "sofa", 2000, 900, 800, "gray", "high");
		Spec unsure = new Spec(true, "sofa", 2000, 900, 800, "gray", "low");
		Spec notFurniture = new Spec(false, "sofa", 2000, 900, 800, "gray", "high");

		assertThat(FurnitureScanScorer.score(Map.of(sofa, List.of(new Run(sure, 0, 0, 1), new Run(unsure, 0, 0, 1))))
			.consistency()).isZero();
		assertThat(FurnitureScanScorer.score(Map.of(sofa,
			List.of(new Run(sure, 0, 0, 1), new Run(notFurniture, 0, 0, 1)))).consistency()).isZero();
	}
}
