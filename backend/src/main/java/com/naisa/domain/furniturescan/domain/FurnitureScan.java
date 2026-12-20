package com.naisa.domain.furniturescan.domain;

import java.time.LocalDateTime;

/** 사진 분석 작업 한 건. spec은 DONE일 때만 있다. */
public record FurnitureScan(Long id, Long projectId, Long requestedBy, String status, String spec,
	String errorMessage, boolean cached, int attempts, Integer inputTokens, Integer outputTokens, Integer latencyMs,
	LocalDateTime createdAt, LocalDateTime updatedAt) {

	public static final String PENDING = "PENDING";
	public static final String PROCESSING = "PROCESSING";
	public static final String DONE = "DONE";
	public static final String FAILED = "FAILED";
}
