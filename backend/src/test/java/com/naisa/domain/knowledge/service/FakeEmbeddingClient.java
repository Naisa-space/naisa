package com.naisa.domain.knowledge.service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.naisa.domain.knowledge.integration.EmbeddingClient;

/** 두 글자 묶음을 해시해 세는 결정적 임베딩. 실제 API 없이 검색 흐름과 재사용을 시험한다. */
class FakeEmbeddingClient implements EmbeddingClient {
	static final int DIMENSIONS = 512;
	final AtomicInteger calls = new AtomicInteger();
	final AtomicInteger embeddedTexts = new AtomicInteger();
	volatile boolean failing;

	@Override public String model() { return "fake-bigram"; }

	@Override
	public List<float[]> embed(List<String> inputs) {
		calls.incrementAndGet();
		if (failing) throw new EmbeddingUnavailableException("테스트 장애");
		embeddedTexts.addAndGet(inputs.size());
		List<float[]> vectors = new ArrayList<>();
		for (String input : inputs) {
			float[] vector = new float[DIMENSIONS];
			for (String gram : KeywordScorer.bigrams(input)) vector[Math.floorMod(gram.hashCode(), DIMENSIONS)] += 1;
			vectors.add(vector);
		}
		return vectors;
	}
}
