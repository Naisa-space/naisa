package com.naisa.domain.moving.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.moving.domain.MovingItem;
import com.naisa.domain.moving.domain.MovingItemKind;
import com.naisa.domain.moving.domain.MovingItemSource;
import com.naisa.domain.moving.domain.MovingVolume;

/** 이삿짐 목록과 서버가 계산한 최신 집계. 모든 변경 API도 이 값을 돌려준다. */
public record MovingInventory(
	Long projectId,
	boolean editable,
	Units units,
	Summary summary,
	List<Item> items) {

	public record Units(String dimension, String volume) {

		static final Units DEFAULT = new Units(MovingVolume.DIMENSION_UNIT, MovingVolume.VOLUME_UNIT);
	}

	/**
	 * 전체 집계. {@code totalVolumeM3}에는 이사 대상이고 세 치수가 모두 있는 품목만 더한다.
	 * {@code unestimatedCount}는 이사 대상이지만 치수가 없어 부피에서 빠진 품목 수다.
	 */
	public record Summary(int itemCount, int includedCount, int excludedCount, int unestimatedCount,
		long includedQuantity, BigDecimal totalVolumeM3) {
	}

	/** 품목별 부피는 포함 여부와 무관하게 계산하고, 치수가 없으면 {@code volumeM3}가 null이다. */
	public record Item(Long id, MovingItemSource source, String sourceFurnitureId, String sourceFurnitureKind,
		MovingItemKind kind, String name, String roomId, String roomName, int quantity,
		BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm, boolean included,
		boolean volumeEstimated, BigDecimal volumeM3, LocalDateTime createdAt, LocalDateTime updatedAt) {

		static Item from(MovingItem item) {
			BigDecimal volume = MovingVolume.cubicMeters(item).orElse(null);
			return new Item(item.id(), item.source(), item.sourceFurnitureId(), item.sourceFurnitureKind(),
				item.kind(), item.name(), item.roomId(), item.roomName(), item.quantity(),
				item.widthMm(), item.depthMm(), item.heightMm(), item.included(), volume != null, volume,
				item.createdAt(), item.updatedAt());
		}
	}

	static MovingInventory of(Long projectId, boolean editable, List<MovingItem> rows) {
		List<Item> items = rows.stream().map(Item::from).toList();
		return new MovingInventory(projectId, editable, Units.DEFAULT, summarize(items), items);
	}

	static Summary summarize(List<Item> items) {
		int included = 0;
		int unestimated = 0;
		long quantity = 0;
		BigDecimal volume = BigDecimal.ZERO;
		for (Item item : items) {
			if (!item.included()) {
				continue;
			}
			included++;
			quantity += item.quantity();
			if (item.volumeEstimated()) {
				volume = volume.add(item.volumeM3());
			}
			else {
				unestimated++;
			}
		}
		return new Summary(items.size(), included, items.size() - included, unestimated, quantity,
			volume.stripTrailingZeros());
	}
}
