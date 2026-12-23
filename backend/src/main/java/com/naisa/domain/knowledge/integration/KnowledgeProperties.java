package com.naisa.domain.knowledge.integration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "naisa.knowledge")
public class KnowledgeProperties {
	/** 지식 문서 위치(classpath 패턴). */
	private String location = "classpath:knowledge/*.md";
	private String embeddingModel = "text-embedding-3-small";
	private Duration embeddingTimeout = Duration.ofSeconds(10);
	/** 한 번에 돌려주는 조각 수. */
	private int topK = 4;
	/** 이 점수보다 낮은 조각은 근거로 쓰지 않는다(코사인 유사도). */
	private double minScore = 0.2;
	/**
	 * 임베딩 검색에서 순위를 매길 때 더하는 키워드 점수 가중치. 순위 점수 = 코사인 유사도 + 가중치 × 키워드 점수(0~1).
	 * 질문 80개 비교(#193)에서 0.3이 가장 좋았다(hit@4 0.914 → 0.986, MRR 0.852 → 0.969). 0이면 임베딩만 쓴다.
	 */
	private double keywordWeight = 0.3;
	/** 임베딩이 실패한 뒤 다시 시도하기까지 기다리는 시간. 그동안은 키워드 검색만 한다. */
	private Duration retryAfter = Duration.ofMinutes(5);

	public String getLocation() { return location; }
	public void setLocation(String location) { this.location = location; }
	public String getEmbeddingModel() { return embeddingModel; }
	public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
	public Duration getEmbeddingTimeout() { return embeddingTimeout; }
	public void setEmbeddingTimeout(Duration embeddingTimeout) { this.embeddingTimeout = embeddingTimeout; }
	public int getTopK() { return topK; }
	public void setTopK(int topK) {
		if (topK < 1 || topK > 10) throw new IllegalArgumentException("topK must be 1..10");
		this.topK = topK;
	}
	public double getMinScore() { return minScore; }
	public void setMinScore(double minScore) { this.minScore = minScore; }
	public double getKeywordWeight() { return keywordWeight; }
	public void setKeywordWeight(double keywordWeight) {
		if (keywordWeight < 0 || keywordWeight > 1) throw new IllegalArgumentException("keywordWeight must be 0..1");
		this.keywordWeight = keywordWeight;
	}
	public Duration getRetryAfter() { return retryAfter; }
	public void setRetryAfter(Duration retryAfter) { this.retryAfter = retryAfter; }
}
