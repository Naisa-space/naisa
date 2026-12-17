package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.moving.service.MovingInventory;

/**
 * 견적 요청에 붙는 이삿짐. 12단계 목록 중 이사 대상(포함) 품목과 치수·수량·미산정 여부, 서버 집계를 담는다.
 * {@code live}가 true면 작성 중이라 지금 목록을 보여 준 것이고, false면 게시 시점에 고정한 스냅샷이다.
 */
public record QuoteInventory(
	boolean live,
	LocalDateTime capturedAt,
	MovingInventory.Units units,
	MovingInventory.Summary summary,
	List<MovingInventory.RoomGroup> rooms,
	List<MovingInventory.Item> items) {

	/** 이사 대상 품목만 남긴다. 집계는 서버가 계산한 값을 그대로 쓴다(제외 품목 수는 summary에 남음). */
	static QuoteInventory from(MovingInventory inventory, boolean live, LocalDateTime capturedAt) {
		return new QuoteInventory(live, capturedAt, inventory.units(), inventory.summary(),
			inventory.rooms().stream().filter(room -> room.summary().includedCount() > 0).toList(),
			inventory.items().stream().filter(MovingInventory.Item::included).toList());
	}
}
