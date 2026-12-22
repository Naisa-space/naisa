package com.naisa.domain.knowledge.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class KnowledgeEmbeddingRepositoryIntegrationTest {
	private static final String HASH = "a".repeat(64);

	@Autowired
	private KnowledgeEmbeddingRepository repository;
	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void clean() {
		jdbc.update("DELETE FROM knowledge_embedding");
	}

	@Test
	void keepsTheFirstVectorAndSeparatesModels() {
		LocalDateTime now = LocalDateTime.now();
		assertThat(repository.insertIfAbsent(HASH, "small", 3, "first", now)).isEqualTo(1);
		assertThat(repository.insertIfAbsent(HASH, "small", 3, "second", now)).isZero();
		assertThat(repository.insertIfAbsent(HASH, "large", 3, "other-model", now)).isEqualTo(1);

		assertThat(repository.findByModel("small")).containsExactly(new KnowledgeEmbeddingRepository.StoredEmbedding(HASH, "first"));
		assertThat(repository.findByModel("large")).extracting(KnowledgeEmbeddingRepository.StoredEmbedding::vector)
			.containsExactly("other-model");
		assertThat(repository.findByModel("none")).isEmpty();
	}

	/** 서버 여러 대가 동시에 색인을 만들어도 한 줄만 남고 아무도 실패하지 않는다. */
	@Test
	void concurrentInsertsOfTheSameChunkLeaveOneRow() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		List<CompletableFuture<Integer>> inserts = IntStream.range(0, 8).mapToObj(index -> CompletableFuture.supplyAsync(() -> {
			try {
				start.await();
				return repository.insertIfAbsent(HASH, "small", 3, "v" + index, LocalDateTime.now());
			}
			catch (InterruptedException exception) {
				throw new IllegalStateException(exception);
			}
		})).toList();
		start.countDown();
		List<Integer> results = inserts.stream().map(future -> future.orTimeout(10, TimeUnit.SECONDS).join()).toList();

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_embedding", Integer.class)).isEqualTo(1);
		assertThat(results).as("성공 1건, 나머지는 예외 없이 0").containsOnlyOnce(1).containsOnly(0, 1);
	}
}
