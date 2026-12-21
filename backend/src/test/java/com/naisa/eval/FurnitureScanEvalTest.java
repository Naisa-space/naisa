package com.naisa.eval;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.furniturescan.domain.FurniturePhoto;
import com.naisa.domain.furniturescan.domain.FurnitureSpec;
import com.naisa.domain.furniturescan.integration.FurnitureScanPrompt;
import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;
import com.naisa.domain.furniturescan.integration.FurnitureVisionClient;
import com.naisa.domain.furniturescan.integration.GmsFurnitureVisionClient;

/**
 * 실제 AI로 정답 세트를 돌리는 평가. 비용이 들어 평소 테스트에서는 돌지 않는다.
 *
 * <pre>
 * FURNITURE_SCAN_EVAL=정답 세트 폴더  (golden.json과 사진)
 * FURNITURE_SCAN_EVAL_RUNS=3          (사진마다 돌릴 횟수, 일관성 측정)
 * GMS_KEY=…  AI_MODEL=…  AI_BASE_URL=… (서버와 같은 설정)
 * ./gradlew test --rerun-tasks --tests com.naisa.eval.FurnitureScanEvalTest
 * (Gradle은 환경 변수 변화를 입력으로 보지 않아, 없이 돌리면 이전 결과로 건너뛸 수 있다)
 * </pre>
 * golden.json: {@code [{"file":"sofa-1.jpg","kind":"sofa","width":2100,"depth":900,"height":850,"tones":["gray"]}]}
 * FURNITURE_SCAN_MODEL=gpt-4o      (선택. 모델끼리 비교할 때)
 * 결과는 build/reports/furniture-scan-eval-{모델}.md에 쓰고, 프롬프트 버전과 함께 남겨 바꾸기 전후를 비교한다.
 */
@EnabledIfEnvironmentVariable(named = "FURNITURE_SCAN_EVAL", matches = ".+")
class FurnitureScanEvalTest {

	private final ObjectMapper mapper = new ObjectMapper();

	@Test
	void evaluateGoldenSet() throws Exception {
		Path folder = Path.of(System.getenv("FURNITURE_SCAN_EVAL"));
		int repeat = Integer.parseInt(System.getenv().getOrDefault("FURNITURE_SCAN_EVAL_RUNS", "3"));
		String key = System.getenv("GMS_KEY");
		// 설정이 빠지면 모든 호출이 실패해 "형식 통과율 0%" 보고서가 나온다. 모델 탓이 아니므로 평가를 멈춘다.
		if (key == null || key.isBlank()) throw new IllegalStateException("GMS_KEY가 없어 평가를 돌릴 수 없습니다.");
		AiProperties ai = new AiProperties();
		ai.setApiKey(key);
		if (System.getenv("AI_MODEL") != null) ai.setModel(System.getenv("AI_MODEL"));
		if (System.getenv("AI_BASE_URL") != null) ai.setBaseUrl(java.net.URI.create(System.getenv("AI_BASE_URL")));
		ai.setResponseTimeout(Duration.ofSeconds(60));
		FurnitureScanProperties scan = new FurnitureScanProperties();
		if (System.getenv("FURNITURE_SCAN_MODEL") != null) scan.setModel(System.getenv("FURNITURE_SCAN_MODEL"));
		GmsFurnitureVisionClient client = new GmsFurnitureVisionClient(ai, scan, mapper);

		Map<FurnitureScanScorer.Expected, List<FurnitureScanScorer.Run>> results = new LinkedHashMap<>();
		for (JsonNode item : mapper.readTree(Files.readString(folder.resolve("golden.json")))) {
			Set<String> tones = new HashSet<>();
			item.get("tones").forEach(tone -> tones.add(tone.asString()));
			FurnitureScanScorer.Expected expected = new FurnitureScanScorer.Expected(item.get("file").asString(),
				item.get("kind").asString(), item.get("width").asInt(), item.get("depth").asInt(),
				item.get("height").asInt(), tones);
			byte[] jpeg = FurniturePhoto.normalize(Files.readAllBytes(folder.resolve(expected.name()))).jpeg();
			List<FurnitureScanScorer.Run> runs = new ArrayList<>();
			for (int i = 0; i < repeat; i++) runs.add(runOnce(client, jpeg));
			results.put(expected, runs);
		}

		FurnitureScanScorer.Report report = FurnitureScanScorer.score(results);
		String markdown = "# 사진 가구 분석 평가\n\n프롬프트 버전 " + FurnitureScanPrompt.VERSION + ", 모델 " + client.model()
			+ ", 사진마다 " + repeat + "회\n\n" + FurnitureScanScorer.markdown(report) + details(results);
		Path out = Path.of("build/reports/furniture-scan-eval-" + client.model().replaceAll("[^A-Za-z0-9._-]", "_") + ".md");
		Files.createDirectories(out.getParent());
		Files.writeString(out, markdown);
		System.out.println(markdown);
	}

	/** 회차별 답. 정답과 나란히 놓아 모델이 어디서 틀리는지 본다. */
	private static String details(Map<FurnitureScanScorer.Expected, List<FurnitureScanScorer.Run>> results) {
		StringBuilder out = new StringBuilder("\n## 회차별 답\n\n| 사진 | 정답 | 답 | 입력/출력 토큰 | 지연 |\n| --- | --- | --- | --- | --- |\n");
		results.forEach((expected, runs) -> runs.forEach(run -> {
			FurnitureScanScorer.Spec spec = run.spec();
			String answer = spec == null ? "형식 오류" : "%s%s %d×%d×%d %s (%s)".formatted(spec.furniture() ? "" : "[가구 아님] ",
				spec.kind(), spec.width(), spec.depth(), spec.height(), spec.tone(), spec.confidence());
			out.append("| %s | %s %d×%d×%d %s | %s | %d/%d | %dms |\n".formatted(expected.name(), expected.kind(),
				expected.width(), expected.depth(), expected.height(), String.join("·", expected.tones()), answer,
				run.inputTokens(), run.outputTokens(), run.latencyMs()));
		}));
		return out.toString();
	}

	private static FurnitureScanScorer.Run runOnce(FurnitureVisionClient client, byte[] jpeg) {
		long started = System.nanoTime();
		try {
			FurnitureVisionClient.Result result = client.describe(jpeg);
			long latency = (System.nanoTime() - started) / 1_000_000;
			FurnitureScanScorer.Spec spec = null;
			try {
				FurnitureSpec read = FurnitureSpec.read(result.output());
				spec = new FurnitureScanScorer.Spec(read.furniture(), read.kind(), read.width(), read.depth(),
					read.height(), read.tone(), read.confidence());
			} catch (FurnitureSpec.InvalidSpecException ignored) {
				// 형식 오류는 스키마 통과율에 센다.
			}
			return new FurnitureScanScorer.Run(spec, result.inputTokens(), result.outputTokens(), latency);
		} catch (FurnitureVisionClient.TransientVisionException exception) {
			// 재시도해도 실패한 일시 오류만 실패 회차로 센다. 인증·설정 오류(BusinessException)는 위로 던져 평가를 멈춘다.
			return new FurnitureScanScorer.Run(null, 0, 0, (System.nanoTime() - started) / 1_000_000);
		}
	}
}
