package com.naisa.domain.floorplanscan.integration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 평면도 인식 설정. AI 공급자·키·주소는 챗봇과 같은 naisa.ai를 쓴다. */
@Component
@ConfigurationProperties(prefix = "naisa.floor-plan-scan")
public class FloorPlanScanProperties {
	/** 사용자가 24시간 동안 AI를 부를 수 있는 횟수. 같은 도면의 결과를 재사용한 것은 세지 않는다. */
	private int dailyLimit = 10;
	private int concurrency = 2;
	private int queueCapacity = 8;
	/** 이 시간보다 오래 끝나지 않은 작업은 실패로 정리한다. */
	private Duration staleAfter = Duration.ofMinutes(5);
	/** 도면은 가구 사진보다 답이 길고 생각도 오래 해 챗봇보다 넉넉히 기다린다. */
	private Duration responseTimeout = Duration.ofSeconds(90);
	/** AI 출력 상한. 방 10개·문창 30개 답이 1,500토큰 안팎이고, 추론 모델은 생각에도 출력 토큰을 쓴다. */
	private int maxOutputTokens = 4000;
	/** 다시 인식할 때 사용자가 덧붙이는 요청 길이 */
	private int maxHintLength = 100;
	/** 형식 오류·일시 오류일 때 다시 묻는 횟수(처음 포함). 도면은 이미지가 커서 사진 분석보다 아낀다. */
	private int maxAttempts = 2;
	private Duration retryBackoff = Duration.ofMillis(500);
	/** low면 512px 한 장(85토큰)이라 싸지만 문·창 선이 뭉개진다. high는 1024px 기준 약 765토큰이다. */
	private String imageDetail = "high";
	/** 평면도 인식에만 쓸 모델. 비우면 챗봇과 같은 naisa.ai.model을 쓴다. */
	private String model = "";

	public int getDailyLimit() { return dailyLimit; }
	public void setDailyLimit(int dailyLimit) { this.dailyLimit = dailyLimit; }
	public int getConcurrency() { return concurrency; }
	public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
	public int getQueueCapacity() { return queueCapacity; }
	public void setQueueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; }
	public Duration getStaleAfter() { return staleAfter; }
	public void setStaleAfter(Duration staleAfter) { this.staleAfter = staleAfter; }
	public Duration getResponseTimeout() { return responseTimeout; }
	public void setResponseTimeout(Duration responseTimeout) { this.responseTimeout = responseTimeout; }
	public int getMaxOutputTokens() { return maxOutputTokens; }
	public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }
	public int getMaxHintLength() { return maxHintLength; }
	public void setMaxHintLength(int maxHintLength) { this.maxHintLength = maxHintLength; }
	public int getMaxAttempts() { return maxAttempts; }
	public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
	public Duration getRetryBackoff() { return retryBackoff; }
	public void setRetryBackoff(Duration retryBackoff) { this.retryBackoff = retryBackoff; }
	public String getImageDetail() { return imageDetail; }
	public void setImageDetail(String imageDetail) {
		this.imageDetail = imageDetail == null || imageDetail.isBlank() ? "high" : imageDetail.trim();
	}
	public String getModel() { return model; }
	public void setModel(String model) { this.model = model == null ? "" : model.trim(); }
}
