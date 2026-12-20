package com.naisa.domain.furniturescan.integration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 사진 가구 분석 설정. AI 공급자·키·주소는 챗봇과 같은 naisa.ai를 쓴다. */
@Component
@ConfigurationProperties(prefix = "naisa.furniture-scan")
public class FurnitureScanProperties {
	/** 사용자가 24시간 동안 AI를 부를 수 있는 횟수. 같은 사진을 다시 올려 결과를 재사용한 것은 세지 않는다. */
	private int dailyLimit = 20;
	/** 동시에 AI를 부르는 작업 수 */
	private int concurrency = 2;
	/** 기다릴 수 있는 작업 수. 넘치면 바로 거절한다. */
	private int queueCapacity = 8;
	/** 이 시간보다 오래 끝나지 않은 작업은 실패로 정리한다. */
	private Duration staleAfter = Duration.ofMinutes(5);
	/** AI 출력 상한. 답은 enum과 정수 몇 개라 100토큰 안팎이지만, 추론 모델은 생각에도 출력 토큰을 쓴다. */
	private int maxOutputTokens = 600;
	/** 형식 오류·일시 오류일 때 다시 묻는 횟수(처음 포함) */
	private int maxAttempts = 2;
	private Duration retryBackoff = Duration.ofMillis(500);
	/** 사진 분석에만 쓸 모델. 비우면 챗봇과 같은 naisa.ai.model을 쓴다. */
	private String model = "";

	public int getDailyLimit() { return dailyLimit; }
	public void setDailyLimit(int dailyLimit) { this.dailyLimit = dailyLimit; }
	public int getConcurrency() { return concurrency; }
	public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
	public int getQueueCapacity() { return queueCapacity; }
	public void setQueueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; }
	public Duration getStaleAfter() { return staleAfter; }
	public void setStaleAfter(Duration staleAfter) { this.staleAfter = staleAfter; }
	public int getMaxOutputTokens() { return maxOutputTokens; }
	public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }
	public int getMaxAttempts() { return maxAttempts; }
	public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
	public Duration getRetryBackoff() { return retryBackoff; }
	public void setRetryBackoff(Duration retryBackoff) { this.retryBackoff = retryBackoff; }
	public String getModel() { return model; }
	public void setModel(String model) { this.model = model == null ? "" : model.trim(); }
}
