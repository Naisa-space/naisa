package com.naisa.domain.knowledge.service;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.knowledge.domain.KnowledgeChunk;
import com.naisa.domain.knowledge.integration.EmbeddingClient;
import com.naisa.domain.knowledge.integration.GmsEmbeddingClient;
import com.naisa.domain.knowledge.integration.KnowledgeProperties;

/**
 * 같은 임베딩 모델(text-embedding-3-small)로 분할·필터·재정렬 조건을 한 번에 하나씩 바꿔 검색 품질을 비교한다(#193).
 * 질문 세트는 docs/rag/eval/questions.jsonl, 결과 표는 docs/measurements/193-rag-retrieval-eval.md에 옮긴다.
 *
 * <p>지표: hit@1·hit@4(정답 문서가 1위·상위 4개 안), MRR, 문서 재현율(질문의 정답 문서 중 상위 4개에 든 비율 평균),
 * 문서에 없는 질문(negative)을 하한으로 걸러 낸 비율. 임베딩은 build/rag-eval/embeddings.json에 모아 두어
 * 다시 돌려도 새 글만 요청한다. 실제 호출 비용이 있어 NAISA_RAG_EVAL=true와 GMS_KEY가 있을 때만 돈다.
 * 실행이 끝나면 생성 평가(scripts/rag-eval/ragas_eval.py)가 읽을 검색 결과를 build/rag-eval/contexts-*.json에 쓴다.
 */
@EnabledIfEnvironmentVariable(named = "NAISA_RAG_EVAL", matches = "true")
class KnowledgeRetrievalExperimentTest {
	private static final Path QUESTIONS = Path.of("..", "docs", "rag", "eval", "questions.jsonl");
	private static final Path DOCS = Path.of("src", "main", "resources", "knowledge");
	private static final Path OUT = Path.of("build", "rag-eval");
	private static final int TOP_K = 4;
	private final ObjectMapper mapper = JsonMapper.builder().build();

	record Question(String id, String type, String text, Set<String> sources, String groundTruth) {
		boolean negative() { return "negative".equals(type); }
	}

	/** 검색 단위. docId로 정답을 맞히고, text를 임베딩하고, keywordText로 키워드 점수를 낸다(서비스와 같게 태그 포함). */
	record Piece(String docId, String category, String label, String text, String context, String keywordText) {
		Piece(String docId, String category, String label, String text, String context) {
			this(docId, category, label, text, context, text);
		}
	}

	record Ranked(Piece piece, double score) { }

	@Test
	void compareSplitFilterRerank() throws IOException {
		assumeTrue(Files.exists(QUESTIONS));
		List<Question> questions = questions();
		CachedEmbeddings embeddings = new CachedEmbeddings(client());

		StringBuilder report = new StringBuilder();
		// 1. 분할: 하한 0.2, 재정렬 없음
		Map<String, List<Piece>> splits = new LinkedHashMap<>();
		splits.put("fixed-500", fixed(500, 50));
		splits.put("section", sections(false, false));
		splits.put("section+path", sections(true, false));
		splits.put("section+path+tags", sections(true, true));
		splits.put("paragraph+path", paragraphs(220));
		report.append("\n## split (min-score 0.2, no rerank)\n").append(Metrics.HEADER);
		for (var split : splits.entrySet()) {
			report.append(row(split.getKey(), evaluate(questions, split.getValue(), embeddings, 0.2, Rerank.NONE)));
		}

		// 2. 필터: section+path, 재정렬 없음
		List<Piece> base = splits.get("section+path");
		report.append("\n## filter (section+path, no rerank)\n").append(Metrics.HEADER);
		for (double minScore : new double[] {0.0, 0.2, 0.25, 0.3, 0.35, 0.4}) {
			report.append(row("min-score " + minScore, evaluate(questions, base, embeddings, minScore, Rerank.NONE)));
		}

		// 3. 재정렬: section+path, 하한 0.2
		report.append("\n## rerank (section+path, min-score 0.2)\n").append(Metrics.HEADER);
		for (Rerank rerank : Rerank.values()) {
			report.append(row(rerank.label, evaluate(questions, base, embeddings, 0.2, rerank)));
		}
		// 4. 재정렬을 고른 뒤 하한을 다시 맞춘다(점수 척도가 바뀌므로).
		report.append("\n## rerank hybrid-0.3 + filter\n").append(Metrics.HEADER);
		for (double minScore : new double[] {0.2, 0.25, 0.3, 0.35, 0.4}) {
			report.append(row("hybrid-0.3 min " + minScore,
				evaluate(questions, base, embeddings, minScore, Rerank.HYBRID_30)));
		}
		// 5. 질문 세트별(처음 32개 / 이번에 더한 48개). 가중치를 질문에 맞춘 것이 아닌지 본다.
		List<Question> original = questions.subList(0, 32);
		List<Question> added = questions.subList(32, questions.size());
		report.append("\n## subsets (section+path, min-score 0.2)\n").append(Metrics.HEADER);
		report.append(row("q01-q32 none", evaluate(original, base, embeddings, 0.2, Rerank.NONE)));
		report.append(row("q01-q32 hybrid-0.3", evaluate(original, base, embeddings, 0.2, Rerank.HYBRID_30)));
		report.append(row("q33-q80 none", evaluate(added, base, embeddings, 0.2, Rerank.NONE)));
		report.append(row("q33-q80 hybrid-0.3", evaluate(added, base, embeddings, 0.2, Rerank.HYBRID_30)));
		report.append(row("section(no path) hybrid-0.3",
			evaluate(questions, splits.get("section"), embeddings, 0.2, Rerank.HYBRID_30)));
		System.out.println("[rag-experiment]" + report);
		Files.createDirectories(OUT);
		Files.writeString(OUT.resolve("retrieval-report.md"), report.toString(), StandardCharsets.UTF_8);

		writeContexts("baseline", questions, base, embeddings, 0.2, Rerank.NONE);
		writeContexts("improved", questions, base, embeddings, 0.2, Rerank.HYBRID_30);
		embeddings.save();
	}

	enum Rerank {
		NONE("none"),
		HYBRID_10("hybrid cos+0.1·kw"),
		HYBRID_20("hybrid cos+0.2·kw"),
		HYBRID_30("hybrid cos+0.3·kw"),
		HYBRID_50("hybrid cos+0.5·kw"),
		RRF("rrf(emb,kw) k=60"),
		DOC_DIVERSE("max 2 per doc");

		final String label;

		Rerank(String label) { this.label = label; }

		double keywordWeight() {
			return switch (this) {
				case HYBRID_10 -> 0.1;
				case HYBRID_20 -> 0.2;
				case HYBRID_30 -> 0.3;
				case HYBRID_50 -> 0.5;
				default -> 0;
			};
		}
	}

	private List<Ranked> search(String query, List<Piece> pieces, KeywordScorer keywords, Map<String, float[]> vectors,
		float[] queryVector, double minScore, Rerank rerank) {
		double[] cosine = new double[pieces.size()];
		double[] keyword = new double[pieces.size()];
		for (int i = 0; i < pieces.size(); i++) {
			cosine[i] = KnowledgeVectors.cosine(queryVector, vectors.get(pieces.get(i).text()));
			keyword[i] = keywords.score(query, i);
		}
		double[] score = new double[pieces.size()];
		switch (rerank) {
			case RRF -> {
				int[] byCosine = order(cosine);
				int[] byKeyword = order(keyword);
				for (int rank = 0; rank < pieces.size(); rank++) {
					score[byCosine[rank]] += 1.0 / (60 + rank + 1);
					score[byKeyword[rank]] += 1.0 / (60 + rank + 1);
				}
			}
			default -> {
				for (int i = 0; i < pieces.size(); i++) score[i] = cosine[i] + rerank.keywordWeight() * keyword[i];
			}
		}
		// 하한은 임베딩 유사도에 건다. RRF·혼합 점수와 척도가 달라도 "근거로 쓸 만한가"는 같은 기준으로 본다.
		List<Integer> kept = IntStream.range(0, pieces.size()).filter(i -> cosine[i] >= minScore).boxed()
			.sorted(Comparator.comparingDouble((Integer i) -> score[i]).reversed()).toList();
		List<Ranked> result = new ArrayList<>();
		Map<String, Integer> perDoc = new HashMap<>();
		for (int i : kept) {
			if (rerank == Rerank.DOC_DIVERSE && perDoc.merge(pieces.get(i).docId(), 1, Integer::sum) > 2) continue;
			result.add(new Ranked(pieces.get(i), score[i]));
			if (result.size() == TOP_K) break;
		}
		return result;
	}

	private static int[] order(double[] values) {
		return IntStream.range(0, values.length).boxed()
			.sorted(Comparator.comparingDouble((Integer i) -> values[i]).reversed())
			.mapToInt(Integer::intValue).toArray();
	}

	record Metrics(int answerable, double hit1, double hit4, double mrr, double docRecall, int negatives,
		int negativesRejected, List<String> misses, Map<String, double[]> byType) {
		static final String HEADER = "| run | hit@1 | hit@4 | MRR | doc recall@4 | negative 거름 | 놓친 질문 | 유형별 hit@4 |\n"
			+ "| --- | ---: | ---: | ---: | ---: | ---: | --- | --- |\n";
	}

	private String row(String name, Metrics m) {
		StringBuilder types = new StringBuilder();
		m.byType().forEach((type, value) -> types.append(type).append(' ')
			.append(String.format(Locale.ROOT, "%.0f/%.0f", value[0], value[1])).append(' '));
		return String.format(Locale.ROOT, "| %s | %.3f | %.3f | %.3f | %.3f | %d/%d | %s | %s|%n", name, m.hit1(),
			m.hit4(), m.mrr(), m.docRecall(), m.negativesRejected(), m.negatives(), String.join(" ", m.misses()),
			types);
	}

	private Metrics evaluate(List<Question> questions, List<Piece> pieces, CachedEmbeddings embeddings,
		double minScore, Rerank rerank) {
		Map<String, float[]> vectors = embeddings.vectors(pieces.stream().map(Piece::text).toList());
		Map<String, float[]> queryVectors = embeddings.vectors(questions.stream().map(Question::text).toList());
		KeywordScorer keywords = new KeywordScorer(pieces.stream().map(Piece::keywordText).toList());
		int answerable = 0, hit1 = 0, hit4 = 0, negatives = 0, rejected = 0;
		double reciprocal = 0, recall = 0;
		List<String> misses = new ArrayList<>();
		Map<String, double[]> byType = new LinkedHashMap<>();
		for (Question question : questions) {
			List<Ranked> ranked = search(question.text(), pieces, keywords, vectors, queryVectors.get(question.text()),
				minScore, rerank);
			if (question.negative()) {
				negatives++;
				if (ranked.isEmpty()) rejected++;
				continue;
			}
			answerable++;
			double[] type = byType.computeIfAbsent(question.type(), key -> new double[2]);
			type[1]++;
			int rank = -1;
			Set<String> found = new HashSet<>();
			for (int i = 0; i < ranked.size(); i++) {
				String doc = ranked.get(i).piece().docId();
				if (question.sources().contains(doc)) {
					found.add(doc);
					if (rank < 0) rank = i + 1;
				}
			}
			recall += (double) found.size() / question.sources().size();
			if (rank == 1) hit1++;
			if (rank > 0) {
				hit4++;
				type[0]++;
				reciprocal += 1.0 / rank;
			}
			else misses.add(question.id());
		}
		return new Metrics(answerable, (double) hit1 / answerable, (double) hit4 / answerable, reciprocal / answerable,
			recall / answerable, negatives, rejected, misses, byType);
	}

	/** 생성 평가가 읽을 질문별 검색 결과 */
	private void writeContexts(String name, List<Question> questions, List<Piece> pieces, CachedEmbeddings embeddings,
		double minScore, Rerank rerank) throws IOException {
		Map<String, float[]> vectors = embeddings.vectors(pieces.stream().map(Piece::text).toList());
		Map<String, float[]> queryVectors = embeddings.vectors(questions.stream().map(Question::text).toList());
		KeywordScorer keywords = new KeywordScorer(pieces.stream().map(Piece::keywordText).toList());
		ArrayNode rows = mapper.createArrayNode();
		for (Question question : questions) {
			ObjectNode row = rows.addObject().put("id", question.id()).put("type", question.type())
				.put("question", question.text()).put("ground_truth", question.groundTruth());
			ArrayNode sources = row.putArray("sources");
			question.sources().forEach(sources::add);
			ArrayNode contexts = row.putArray("contexts");
			ArrayNode docs = row.putArray("retrieved_docs");
			for (Ranked ranked : search(question.text(), pieces, keywords, vectors, queryVectors.get(question.text()),
				minScore, rerank)) {
				contexts.add(ranked.piece().context());
				docs.add(ranked.piece().docId());
			}
		}
		Files.writeString(OUT.resolve("contexts-" + name + ".json"), mapper.writeValueAsString(rows), StandardCharsets.UTF_8);
	}

	// ---- 분할 방식 ----

	private List<String> markdown() throws IOException {
		try (var stream = Files.list(DOCS)) {
			return stream.filter(path -> path.toString().endsWith(".md")).sorted().map(path -> {
				try {
					return Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n");
				}
				catch (IOException exception) {
					throw new IllegalStateException(exception);
				}
			}).toList();
		}
	}

	/** 지금 서비스와 같은 '## ' 분할. path면 '문서 제목 > 섹션'을, tags면 문서 태그를 앞에 붙인다. */
	private List<Piece> sections(boolean path, boolean tags) throws IOException {
		List<Piece> pieces = new ArrayList<>();
		for (String doc : markdown()) {
			for (KnowledgeChunk chunk : KnowledgeChunker.split(doc)) {
				String text = (path ? chunk.title() + " > " + chunk.section() + "\n" : "")
					+ (tags ? "태그: " + String.join(", ", chunk.tags()) + "\n" : "") + chunk.body();
				// 키워드 색인은 서비스(KnowledgeSearchService.index)와 같이 '경로 + 본문 + 태그'로 만든다.
				pieces.add(new Piece(chunk.docId(), chunk.category(), chunk.section(), text,
					chunk.embeddingText(), chunk.embeddingText() + " " + String.join(" ", chunk.tags())));
			}
		}
		return pieces;
	}

	/** 섹션 안을 빈 줄·목록 단위로 묶어 max자 안팎으로 더 잘게 나눈다. 각 조각 앞에 경로를 붙인다. */
	private List<Piece> paragraphs(int max) throws IOException {
		List<Piece> pieces = new ArrayList<>();
		for (String doc : markdown()) {
			for (KnowledgeChunk chunk : KnowledgeChunker.split(doc)) {
				String path = chunk.title() + " > " + chunk.section() + "\n";
				StringBuilder current = new StringBuilder();
				for (String line : chunk.body().split("\n")) {
					if (!current.isEmpty() && current.length() + line.length() > max) {
						pieces.add(new Piece(chunk.docId(), chunk.category(), chunk.section(), path + current.toString().strip(),
							path + current.toString().strip()));
						current.setLength(0);
					}
					current.append(line).append('\n');
				}
				if (!current.toString().isBlank()) {
					pieces.add(new Piece(chunk.docId(), chunk.category(), chunk.section(), path + current.toString().strip(),
						path + current.toString().strip()));
				}
			}
		}
		return pieces;
	}

	/** 헤더를 무시한 고정 길이 분할(README의 기준선). 문서 본문을 size자씩, overlap자 겹쳐 자른다. */
	private List<Piece> fixed(int size, int overlap) throws IOException {
		List<Piece> pieces = new ArrayList<>();
		for (String doc : markdown()) {
			int end = doc.indexOf("\n---\n", 4);
			String id = doc.lines().filter(line -> line.startsWith("id:")).findFirst().orElseThrow().substring(3).trim();
			String category = doc.lines().filter(line -> line.startsWith("category:")).findFirst().orElse("category: ")
				.substring(9).trim();
			String body = doc.substring(end + 5).replaceAll("(?m)^#+ ", "").strip();
			for (int start = 0; start < body.length(); start += size - overlap) {
				String text = body.substring(start, Math.min(body.length(), start + size));
				pieces.add(new Piece(id, category, "@" + start, text, text));
				if (start + size >= body.length()) break;
			}
		}
		return pieces;
	}

	private List<Question> questions() throws IOException {
		List<Question> questions = new ArrayList<>();
		for (String line : Files.readAllLines(QUESTIONS, StandardCharsets.UTF_8)) {
			if (line.isBlank()) continue;
			JsonNode node = mapper.readTree(line);
			Set<String> sources = new HashSet<>();
			node.get("sources").forEach(source -> sources.add(source.stringValue()));
			questions.add(new Question(node.get("id").stringValue(), node.get("type").stringValue(),
				node.get("question").stringValue(), sources, node.get("ground_truth").stringValue()));
		}
		return questions;
	}

	private EmbeddingClient client() {
		AiProperties ai = new AiProperties();
		ai.setApiKey(System.getenv("GMS_KEY"));
		return new GmsEmbeddingClient(ai, new KnowledgeProperties(), mapper);
	}

	/** 글의 해시로 임베딩을 모아 둔다. 실험마다 같은 글을 다시 요청하지 않는다. */
	private final class CachedEmbeddings {
		private final EmbeddingClient client;
		private final Path file = OUT.resolve("embeddings.json");
		private final Map<String, float[]> byHash = new HashMap<>();

		CachedEmbeddings(EmbeddingClient client) throws IOException {
			this.client = client;
			if (Files.exists(file)) {
				mapper.readTree(file.toFile()).properties().forEach(entry ->
					byHash.put(entry.getKey(), KnowledgeVectors.decode(entry.getValue().stringValue())));
			}
		}

		Map<String, float[]> vectors(List<String> texts) {
			List<String> missing = texts.stream().distinct().filter(text -> !byHash.containsKey(hash(text))).toList();
			for (int from = 0; from < missing.size(); from += 64) {
				List<String> batch = missing.subList(from, Math.min(missing.size(), from + 64));
				List<float[]> created = client.embed(batch);
				for (int i = 0; i < batch.size(); i++) byHash.put(hash(batch.get(i)), created.get(i));
			}
			Map<String, float[]> result = new HashMap<>();
			texts.forEach(text -> result.put(text, byHash.get(hash(text))));
			return result;
		}

		void save() throws IOException {
			ObjectNode root = mapper.createObjectNode();
			byHash.forEach((key, vector) -> root.put(key, KnowledgeVectors.encode(vector)));
			Files.writeString(file, mapper.writeValueAsString(root), StandardCharsets.UTF_8);
		}

		private static String hash(String text) {
			try {
				return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(("text-embedding-3-small\n" + text).getBytes(StandardCharsets.UTF_8)));
			}
			catch (NoSuchAlgorithmException exception) {
				throw new IllegalStateException(exception);
			}
		}
	}
}
