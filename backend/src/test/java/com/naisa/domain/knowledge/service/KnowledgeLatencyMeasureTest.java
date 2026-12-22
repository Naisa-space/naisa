package com.naisa.domain.knowledge.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import tools.jackson.databind.json.JsonMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.knowledge.integration.GmsEmbeddingClient;
import com.naisa.domain.knowledge.integration.KnowledgeProperties;

/** 첫 검색이 기다리는 시간을 잰다(실제 GMS). docs/measurements/150-fengshui-rag.md에 기록. */
@EnabledIfEnvironmentVariable(named = "NAISA_RAG_EVAL", matches = "true")
class KnowledgeLatencyMeasureTest {
	private static final String QUERY = "침대 머리는 어느 방향이 좋아?";

	@Test
	void measureFirstSearch() {
		AiProperties ai = new AiProperties();
		ai.setApiKey(System.getenv("GMS_KEY"));
		KnowledgeProperties properties = new KnowledgeProperties();
		GmsEmbeddingClient client = new GmsEmbeddingClient(ai, properties, JsonMapper.shared());
		List<Long> cold = new ArrayList<>(), restart = new ArrayList<>(), warm = new ArrayList<>(), keyword = new ArrayList<>();
		for (int run = 0; run < 3; run++) {
			InMemoryEmbeddingRepository repository = new InMemoryEmbeddingRepository();
			cold.add(time(() -> new KnowledgeSearchService(properties, client, repository).search(QUERY)));
			restart.add(time(() -> new KnowledgeSearchService(properties, client, repository).search(QUERY)));
			KnowledgeSearchService warmed = new KnowledgeSearchService(properties, client, repository);
			warmed.warmUp();
			warm.add(time(() -> warmed.search(QUERY)));
		}
		FakeEmbeddingClient broken = new FakeEmbeddingClient();
		broken.failing = true;
		KnowledgeSearchService fallback = new KnowledgeSearchService(properties, broken, new InMemoryEmbeddingRepository());
		fallback.search(QUERY);
		for (int run = 0; run < 20; run++) keyword.add(time(() -> fallback.search(QUERY)));
		System.out.println("[rag-latency] 첫 검색(저장 없음) ms=" + cold);
		System.out.println("[rag-latency] 재시작 뒤 첫 검색(DB 재사용) ms=" + restart);
		System.out.println("[rag-latency] 미리 색인한 뒤 검색 ms=" + warm);
		Collections.sort(keyword);
		System.out.println("[rag-latency] 키워드 검색 중앙값 ms=" + keyword.get(keyword.size() / 2) + " 전체=" + keyword);
	}

	private static long time(Runnable action) {
		long started = System.nanoTime();
		action.run();
		return (System.nanoTime() - started) / 1_000_000;
	}
}
