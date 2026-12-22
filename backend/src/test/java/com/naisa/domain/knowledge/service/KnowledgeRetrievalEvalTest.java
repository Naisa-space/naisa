package com.naisa.domain.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.knowledge.integration.EmbeddingClient;
import com.naisa.domain.knowledge.integration.GmsEmbeddingClient;
import com.naisa.domain.knowledge.integration.KnowledgeProperties;

/**
 * docs/rag/eval/questions.jsonl로 검색 품질을 잰다.
 * hit@4 = 정답 문서(sources 중 하나)가 상위 4개 안에 있는 질문 비율, MRR = 첫 정답 순위의 역수 평균.
 * negative 질문(문서에 없는 내용)은 정답 문서가 없으므로 hit 계산에서 빼고, 상위 점수만 기록한다.
 */
class KnowledgeRetrievalEvalTest {
	private static final Path QUESTIONS = Path.of("..", "docs", "rag", "eval", "questions.jsonl");
	private static final Path KNOWLEDGE_DOCS = Path.of("..", "docs", "rag", "knowledge");
	private final ObjectMapper objectMapper = JsonMapper.builder().build();

	@Test
	void keywordFallbackFindsTheRightDocumentForMostQuestions() throws IOException {
		assumeTrue(Files.exists(QUESTIONS), "저장소 루트의 docs가 없는 빌드(Docker)에서는 건너뛴다");
		FakeEmbeddingClient client = new FakeEmbeddingClient();
		client.failing = true;
		Report report = evaluate(client, 0);
		System.out.println("[rag-eval] keyword " + report);
		assertThat(report.hitAt4()).isGreaterThanOrEqualTo(0.75);
	}

	/** 실제 GMS 임베딩으로 잰다. NAISA_RAG_EVAL=true와 GMS_KEY가 있을 때만 돈다(호출 비용). */
	@Test
	@EnabledIfEnvironmentVariable(named = "NAISA_RAG_EVAL", matches = "true")
	void realEmbeddingRetrieval() throws IOException {
		assumeTrue(Files.exists(QUESTIONS));
		AiProperties ai = new AiProperties();
		ai.setApiKey(System.getenv("GMS_KEY"));
		KnowledgeProperties properties = new KnowledgeProperties();
		EmbeddingClient client = new GmsEmbeddingClient(ai, properties, objectMapper);
		for (double minScore : new double[] {0.0, 0.15, 0.2, 0.25}) {
			Report report = evaluate(client, minScore);
			System.out.println("[rag-eval] embedding min-score=" + minScore + " " + report);
		}
	}

	@Test
	void shippedKnowledgeMatchesDocs() throws IOException {
		assumeTrue(Files.isDirectory(KNOWLEDGE_DOCS));
		List<Path> docs;
		try (var stream = Files.list(KNOWLEDGE_DOCS)) {
			docs = stream.filter(path -> path.toString().endsWith(".md")).sorted().toList();
		}
		Path resources = Path.of("src", "main", "resources", "knowledge");
		Set<String> shipped;
		try (var stream = Files.list(resources)) {
			shipped = stream.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
		}
		assertThat(shipped).containsExactlyInAnyOrderElementsOf(docs.stream().map(path -> path.getFileName().toString()).toList());
		for (Path doc : docs) {
			assertThat(Files.readString(resources.resolve(doc.getFileName()), StandardCharsets.UTF_8))
				.as("docs/rag/knowledge와 backend 리소스가 다르다: " + doc.getFileName() + " (cp로 다시 복사)")
				.isEqualTo(Files.readString(doc, StandardCharsets.UTF_8));
		}
	}

	private Report evaluate(EmbeddingClient client, double minScore) throws IOException {
		KnowledgeProperties properties = new KnowledgeProperties();
		properties.setMinScore(minScore);
		KnowledgeSearchService service = new KnowledgeSearchService(properties, client, new InMemoryEmbeddingRepository());
		int answerable = 0, hits = 0;
		double reciprocal = 0;
		List<String> misses = new ArrayList<>();
		List<String> negatives = new ArrayList<>();
		for (String line : Files.readAllLines(QUESTIONS, StandardCharsets.UTF_8)) {
			if (line.isBlank()) continue;
			JsonNode question = objectMapper.readTree(line);
			KnowledgeSearchService.Result result = service.search(question.get("question").stringValue());
			List<String> ranked = result.hits().stream().map(hit -> hit.chunk().docId()).toList();
			if ("negative".equals(question.get("type").stringValue())) {
				negatives.add(question.get("id").stringValue() + "=" + (result.hits().isEmpty() ? "없음"
					: String.format("%.2f", result.hits().getFirst().score())));
				continue;
			}
			Set<String> expected = new java.util.HashSet<>();
			question.get("sources").forEach(source -> expected.add(source.stringValue()));
			answerable++;
			int rank = -1;
			for (int i = 0; i < ranked.size(); i++) {
				if (expected.contains(ranked.get(i))) { rank = i + 1; break; }
			}
			if (rank > 0) { hits++; reciprocal += 1.0 / rank; }
			else misses.add(question.get("id").stringValue());
		}
		return new Report(answerable, (double) hits / answerable, reciprocal / answerable, misses, negatives);
	}

	record Report(int questions, double hitAt4, double mrr, List<String> misses, List<String> negativeTopScores) {
		@Override public String toString() {
			return String.format("questions=%d hit@4=%.3f mrr=%.3f misses=%s negativeTop=%s",
				questions, hitAt4, mrr, misses, negativeTopScores);
		}
	}
}
