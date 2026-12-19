package com.naisa.domain.quote.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.moving.domain.MovingItemKind;
import com.naisa.domain.moving.service.MovingInventory;

/**
 * 업체가 보는 이삿짐. 게시 시점 고정본에서 작업에 필요한 값만 옮긴다.
 * 품목·가구·방의 내부 ID와 이사 대상에서 뺀 품목 수는 담지 않는다.
 */
public record PartnerQuoteInventory(LocalDateTime capturedAt, MovingInventory.Units units, Summary summary,
	List<Item> items) {

	/** {@code unestimatedCount}는 치수가 없어 부피 합에서 빠진 품목 수 */
	public record Summary(int itemCount, long totalQuantity, int unestimatedCount, BigDecimal totalVolumeM3) {
	}

	public record Item(MovingItemKind kind, String name, String roomName, int quantity, BigDecimal widthMm,
		BigDecimal depthMm, BigDecimal heightMm, BigDecimal volumeM3) {
	}

	static PartnerQuoteInventory of(QuoteInventory snapshot) {
		MovingInventory.Summary summary = snapshot.summary();
		return new PartnerQuoteInventory(snapshot.capturedAt(), snapshot.units(),
			new Summary(summary.includedCount(), summary.includedQuantity(), summary.unestimatedCount(),
				summary.totalVolumeM3()),
			snapshot.items().stream().map(item -> new Item(item.kind(), item.name(), item.roomName(), item.quantity(),
				item.widthMm(), item.depthMm(), item.heightMm(), item.volumeM3())).toList());
	}
}
