package com.naisa.domain.floorplanscan.domain;

import java.time.LocalDateTime;

/** 평면도 인식 작업 한 건. layout은 DONE일 때만 있다. */
public record FloorPlanScan(Long id, Long projectId, Long requestedBy, String status, String layout,
	String errorMessage, boolean cached, int attempts, Integer inputTokens, Integer outputTokens, Integer latencyMs,
	LocalDateTime createdAt, LocalDateTime updatedAt) {

	public static final String PENDING = "PENDING";
	public static final String PROCESSING = "PROCESSING";
	public static final String DONE = "DONE";
	public static final String FAILED = "FAILED";
}
