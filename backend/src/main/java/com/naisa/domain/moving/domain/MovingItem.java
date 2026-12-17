package com.naisa.domain.moving.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovingItem(
	Long id,
	Long projectId,
	MovingItemSource source,
	String sourceFurnitureId,
	String sourceFurnitureKind,
	MovingItemKind kind,
	String name,
	String roomId,
	String roomName,
	int quantity,
	BigDecimal widthMm,
	BigDecimal depthMm,
	BigDecimal heightMm,
	boolean included,
	Long createdBy,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {
}
