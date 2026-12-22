package com.naisa.domain.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.naisa.domain.knowledge.integration.KnowledgeProperties;
import com.naisa.domain.knowledge.service.KnowledgeSearchService.Mode;

class KnowledgeSearchServiceTest {
	private final KnowledgeProperties properties = new KnowledgeProperties();
	private final FakeEmbeddingClient client = new FakeEmbeddingClient();
	private final InMemoryEmbeddingRepository repository = new InMemoryEmbeddingRepository();
	private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-22T00:00:00Z"));
	private final Clock clock = new Clock() {
		@Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
		@Override public Clock withZone(java.time.ZoneId zone) { return this; }
		@Override public Instant instant() { return now.get(); }
	};

	private KnowledgeSearchService service() {
		properties.setMinScore(0.05);
		return new KnowledgeSearchService(properties, client, repository, clock);
	}

	@Test
	void returnsTopFourChunksByEmbedding() {
		KnowledgeSearchService.Result result = service().search("개경에 사탑비보설로 절을 세운 이유");

		assertThat(result.mode()).isEqualTo(Mode.EMBEDDING);
		assertThat(result.hits()).hasSizeLessThanOrEqualTo(4).isNotEmpty();
		assertThat(result.hits().getFirst().chunk().docId()).isEqualTo("05_bibo");
		assertThat(result.hits()).isSortedAccordingTo((a, b) -> Double.compare(b.score(), a.score()));
	}

	@Test
	void storesEmbeddingsOnceAndReusesThemAfterRestart() {
		KnowledgeSearchService first = service();
		first.search("배산임수");
		int chunks = first.chunks().size();
		assertThat(repository.rows).hasSize(chunks);
		assertThat(client.embeddedTexts.get()).isEqualTo(chunks + 1);

		client.embeddedTexts.set(0);
		new KnowledgeSearchService(properties, client, repository, clock).search("배산임수");

		assertThat(client.embeddedTexts.get()).as("다시 켜도 질문 하나만 임베딩").isEqualTo(1);
	}

	@Test
	void fallsBackToKeywordSearchAndRetriesEmbeddingLater() {
		client.failing = true;
		KnowledgeSearchService service = service();

		KnowledgeSearchService.Result result = service.search("현관 앞 거울");
		assertThat(result.mode()).isEqualTo(Mode.KEYWORD);
		assertThat(result.hits()).isNotEmpty();
		int callsAfterFailure = client.calls.get();

		service.search("현관 앞 거울");
		assertThat(client.calls.get()).as("쉬는 동안은 임베딩을 부르지 않는다").isEqualTo(callsAfterFailure);

		client.failing = false;
		now.set(now.get().plus(properties.getRetryAfter()).plus(Duration.ofSeconds(1)));
		assertThat(service.search("현관 앞 거울").mode()).isEqualTo(Mode.EMBEDDING);
	}

	@Test
	void fallsBackWhenOnlyTheQueryEmbeddingFails() {
		KnowledgeSearchService service = service();
		service.search("남향");
		client.failing = true;

		assertThat(service.search("남향 거실 채광").mode()).isEqualTo(Mode.KEYWORD);
	}

	@Test
	void emptyQueryFindsNothing() {
		assertThat(service().search("  ").hits()).isEmpty();
		assertThat(client.calls.get()).isZero();
	}
}
