package com.naisa.domain.knowledge.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import com.naisa.domain.knowledge.domain.KnowledgeChunk;
import com.naisa.domain.knowledge.integration.EmbeddingClient;
import com.naisa.domain.knowledge.integration.EmbeddingClient.EmbeddingUnavailableException;
import com.naisa.domain.knowledge.integration.KnowledgeProperties;
import com.naisa.domain.knowledge.repository.KnowledgeEmbeddingRepository;

/**
 * 풍수·사주·실내환경 지식 문서 검색.
 *
 * <ol>
 *   <li>처음 검색할 때 문서를 '## ' 단위로 나누고, DB에 없는 조각만 임베딩해 저장한다(서버를 다시 켜도 재사용).</li>
 *   <li>질문을 임베딩해 코사인 유사도가 하한(minScore) 이상인 조각 가운데, 코사인 유사도 + keywordWeight × 키워드 점수가
 *       높은 조각 topK개를 돌려준다. 임베딩은 뜻이 비슷한 조각을, 키워드는 질문의 낱말(한자어·고유명사)이 그대로 든
 *       조각을 잘 찾아 둘을 섞는다(#193).</li>
 *   <li>임베딩을 쓸 수 없으면(키 없음, 장애, 시간 초과) 두 글자 묶음 키워드 검색으로 답한다.
 *       실패한 뒤 retryAfter 동안은 임베딩을 다시 부르지 않아 챗봇 응답이 늦어지지 않게 한다.</li>
 * </ol>
 */
@Service
public class KnowledgeSearchService {
	private static final Logger log = LoggerFactory.getLogger(KnowledgeSearchService.class);

	private final KnowledgeProperties properties;
	private final EmbeddingClient embeddingClient;
	private final KnowledgeEmbeddingRepository repository;
	private final Clock clock;

	private volatile Index index;
	private volatile Instant embeddingRetryAt = Instant.MIN;

	@Autowired
	public KnowledgeSearchService(KnowledgeProperties properties, EmbeddingClient embeddingClient,
		KnowledgeEmbeddingRepository repository) {
		this(properties, embeddingClient, repository, Clock.systemUTC());
	}

	KnowledgeSearchService(KnowledgeProperties properties, EmbeddingClient embeddingClient,
		KnowledgeEmbeddingRepository repository, Clock clock) {
		this.properties = properties;
		this.embeddingClient = embeddingClient;
		this.repository = repository;
		this.clock = clock;
	}

	public enum Mode { EMBEDDING, KEYWORD }

	/** score는 순위 점수다. 임베딩 검색이면 코사인 유사도에 키워드 점수를 더한 값, 키워드 검색이면 키워드 점수다. */
	public record Hit(KnowledgeChunk chunk, double score) { }

	public record Result(Mode mode, List<Hit> hits) { }

	/**
	 * 색인을 미리 만든다. 서버가 뜬 뒤 별도 스레드에서 불러, 첫 질문을 한 사용자가 문서 86조각의 임베딩을 기다리지 않게 한다.
	 * 실패해도 검색할 때 다시 만들므로 예외를 밖으로 내지 않는다.
	 */
	public void warmUp() {
		long started = System.nanoTime();
		try {
			Index current = index();
			log.info("지식 색인 준비 {}ms (임베딩 {})", (System.nanoTime() - started) / 1_000_000,
				current.vectors != null ? "사용" : "없음, 키워드 검색");
		}
		catch (RuntimeException exception) {
			log.warn("지식 색인을 미리 만들지 못했습니다. 첫 검색 때 다시 시도합니다: {}", exception.getMessage());
		}
	}

	public List<KnowledgeChunk> chunks() {
		return index().chunks;
	}

	public Result search(String query) {
		return search(query, properties.getTopK());
	}

	public Result search(String query, int topK) {
		String trimmed = query == null ? "" : query.strip();
		if (trimmed.isEmpty()) return new Result(Mode.KEYWORD, List.of());
		Index current = index();
		if (current.vectors != null && embeddingAllowed()) {
			try {
				float[] queryVector = embeddingClient.embed(List.of(trimmed)).getFirst();
				double weight = properties.getKeywordWeight();
				double minScore = properties.getMinScore();
				return new Result(Mode.EMBEDDING, IntStream.range(0, current.chunks.size())
					.mapToObj(i -> {
						double cosine = KnowledgeVectors.cosine(queryVector, current.vectors[i]);
						// 하한은 임베딩 유사도에 건다. 키워드만 겹치고 뜻이 먼 조각은 근거로 쓰지 않는다.
						return cosine < minScore ? null
							: new Hit(current.chunks.get(i), cosine + weight * current.keywords.score(trimmed, i));
					})
					.filter(java.util.Objects::nonNull)
					.sorted(Comparator.comparingDouble(Hit::score).reversed())
					.limit(topK)
					.toList());
			}
			catch (EmbeddingUnavailableException exception) {
				pauseEmbedding(exception);
			}
		}
		return new Result(Mode.KEYWORD, top(current, i -> current.keywords.score(trimmed, i), topK, 0.2));
	}

	private List<Hit> top(Index current, java.util.function.IntToDoubleFunction scorer, int topK, double minScore) {
		return IntStream.range(0, current.chunks.size())
			.mapToObj(i -> new Hit(current.chunks.get(i), scorer.applyAsDouble(i)))
			.filter(hit -> hit.score() >= minScore)
			.sorted(Comparator.comparingDouble(Hit::score).reversed())
			.limit(topK)
			.toList();
	}

	private Index index() {
		Index current = index;
		// 임베딩 없이 만든 색인은 다시 시도할 때가 되면 새로 만든다.
		if (current != null && (current.vectors != null || !embeddingAllowed())) return current;
		synchronized (this) {
			current = index;
			if (current != null && (current.vectors != null || !embeddingAllowed())) return current;
			List<KnowledgeChunk> chunks = current != null ? current.chunks : loadChunks();
			index = current = new Index(chunks, embedAll(chunks),
				current != null ? current.keywords : new KeywordScorer(chunks.stream()
					.map(chunk -> chunk.embeddingText() + " " + String.join(" ", chunk.tags())).toList()));
			return current;
		}
	}

	/** 저장된 임베딩을 읽고 빠진 것만 한 번에 요청한다. 실패하면 null(키워드 검색만 가능). */
	private float[][] embedAll(List<KnowledgeChunk> chunks) {
		if (!embeddingAllowed()) return null;
		String model = embeddingClient.model();
		Map<String, float[]> stored = new HashMap<>();
		try {
			repository.findByModel(model).forEach(row -> stored.put(row.contentHash(), KnowledgeVectors.decode(row.vector())));
		}
		catch (RuntimeException exception) {
			log.warn("저장된 지식 임베딩을 읽지 못해 새로 요청합니다: {}", exception.getMessage());
		}
		List<Integer> missing = new ArrayList<>();
		float[][] vectors = new float[chunks.size()][];
		for (int i = 0; i < chunks.size(); i++) {
			vectors[i] = stored.get(chunks.get(i).contentHash());
			if (vectors[i] == null) missing.add(i);
		}
		if (!missing.isEmpty()) {
			try {
				List<float[]> created = embeddingClient.embed(missing.stream().map(i -> chunks.get(i).embeddingText()).toList());
				LocalDateTime now = LocalDateTime.now(clock);
				for (int j = 0; j < missing.size(); j++) {
					int i = missing.get(j);
					vectors[i] = created.get(j);
					try {
						repository.insertIfAbsent(chunks.get(i).contentHash(), model, vectors[i].length,
							KnowledgeVectors.encode(vectors[i]), now);
					}
					catch (RuntimeException exception) {
						log.warn("지식 임베딩을 저장하지 못했습니다(이번 실행에서는 메모리 값을 씁니다): {}", exception.getMessage());
					}
				}
			}
			catch (EmbeddingUnavailableException exception) {
				pauseEmbedding(exception);
				return null;
			}
		}
		log.info("지식 문서 조각 {}개 색인(저장된 임베딩 재사용 {}개, 새로 만든 것 {}개)",
			chunks.size(), chunks.size() - missing.size(), missing.size());
		return vectors;
	}

	private boolean embeddingAllowed() {
		return !Instant.now(clock).isBefore(embeddingRetryAt);
	}

	private void pauseEmbedding(EmbeddingUnavailableException exception) {
		embeddingRetryAt = Instant.now(clock).plus(properties.getRetryAfter());
		log.warn("임베딩을 쓸 수 없어 {} 동안 키워드 검색으로 답합니다: {}", properties.getRetryAfter(), exception.getMessage());
	}

	private List<KnowledgeChunk> loadChunks() {
		try {
			Resource[] resources = new PathMatchingResourcePatternResolver().getResources(properties.getLocation());
			Arrays.sort(resources, Comparator.comparing(Resource::getFilename, Comparator.nullsLast(String::compareTo)));
			List<KnowledgeChunk> chunks = new ArrayList<>();
			for (Resource resource : resources) {
				try (InputStream input = resource.getInputStream()) {
					chunks.addAll(KnowledgeChunker.split(new String(input.readAllBytes(), StandardCharsets.UTF_8)));
				}
			}
			return List.copyOf(chunks);
		}
		catch (IOException exception) {
			throw new IllegalStateException("지식 문서를 읽지 못했습니다.", exception);
		}
	}

	private record Index(List<KnowledgeChunk> chunks, float[][] vectors, KeywordScorer keywords) { }
}
