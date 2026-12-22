package com.naisa.domain.knowledge.integration;

import java.util.List;

/** 글을 벡터로 바꾼다. 실패하면 {@link EmbeddingUnavailableException}을 던지고, 검색은 키워드로 내려간다. */
public interface EmbeddingClient {
	/** 모델 이름. 저장한 임베딩은 모델이 같을 때만 재사용한다. */
	String model();

	/** inputs와 같은 순서의 벡터 목록. */
	List<float[]> embed(List<String> inputs);

	class EmbeddingUnavailableException extends RuntimeException {
		public EmbeddingUnavailableException(String message) { super(message); }
	}
}
