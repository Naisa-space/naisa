package com.naisa.domain.moving.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.naisa.domain.moving.domain.MovingItem;
import com.naisa.domain.moving.domain.MovingItemKind;
import com.naisa.domain.moving.domain.MovingItemSource;
import com.naisa.domain.moving.domain.MovingVolume;

/**
 * 이삿짐 목록과 서버가 계산한 최신 집계. 모든 변경 API도 이 값을 돌려준다.
 * 화면은 전체({@code summary}), 방별({@code rooms[].summary}), 종류별({@code kinds[]}),
 * 방 안의 종류별({@code rooms[].kinds[]}) 집계를 그대로 표시하고 따로 더하지 않는다.
 */
public record MovingInventory(
	Long projectId,
	boolean editable,
	Units units,
	Summary summary,
	List<RoomGroup> rooms,
	List<KindGroup> kinds,
	List<Item> items) {

	/** 방을 확인할 수 없는 품목의 방 키와 표시 이름 */
	public static final String UNCLASSIFIED_KEY = "UNCLASSIFIED";
	public static final String UNCLASSIFIED_NAME = "미분류";

	public record Units(String dimension, String volume) {

		static final Units DEFAULT = new Units(MovingVolume.DIMENSION_UNIT, MovingVolume.VOLUME_UNIT);
	}

	/**
	 * 집계. {@code totalVolumeM3}에는 이사 대상이고 세 치수가 모두 있는 품목만 더한다.
	 * {@code unestimatedCount}는 이사 대상이지만 치수가 없어 부피에서 빠진 품목 수다.
	 */
	public record Summary(int itemCount, int includedCount, int excludedCount, int unestimatedCount,
		long includedQuantity, BigDecimal totalVolumeM3) {
	}

	/**
	 * 방별 집계. {@code roomKey}는 필터 값으로 쓰며 방 ID 또는 {@value #UNCLASSIFIED_KEY}다.
	 * {@code available}은 지금 워크스페이스에 있는 방인지 나타내며, 품목을 이 방으로 옮길 수 있다.
	 */
	public record RoomGroup(String roomKey, String roomId, String roomName, boolean unclassified, boolean available,
		Summary summary, List<KindGroup> kinds) {
	}

	public record KindGroup(MovingItemKind kind, Summary summary) {
	}

	/** 품목별 부피는 포함 여부와 무관하게 계산하고, 치수가 없으면 {@code volumeM3}가 null이다. */
	public record Item(Long id, MovingItemSource source, String sourceFurnitureId, String sourceFurnitureKind,
		MovingItemKind kind, String name, String roomKey, String roomId, String roomName, int quantity,
		BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm, boolean included,
		boolean volumeEstimated, BigDecimal volumeM3, LocalDateTime createdAt, LocalDateTime updatedAt) {

		static Item from(MovingItem item) {
			BigDecimal volume = MovingVolume.cubicMeters(item).orElse(null);
			boolean unclassified = item.roomId() == null;
			return new Item(item.id(), item.source(), item.sourceFurnitureId(), item.sourceFurnitureKind(),
				item.kind(), item.name(), unclassified ? UNCLASSIFIED_KEY : item.roomId(), item.roomId(),
				unclassified ? UNCLASSIFIED_NAME : item.roomName(), item.quantity(),
				item.widthMm(), item.depthMm(), item.heightMm(), item.included(), volume != null, volume,
				item.createdAt(), item.updatedAt());
		}
	}

	/** 워크스페이스에 지금 있는 방. 품목이 없어도 방 필터와 선택지에 보여 준다. */
	public record Room(String id, String name) {
	}

	static MovingInventory of(Long projectId, boolean editable, List<MovingItem> rows, List<Room> workspaceRooms) {
		List<Item> items = rows.stream().map(Item::from).toList();
		return new MovingInventory(projectId, editable, Units.DEFAULT, summarize(items),
			groupByRoom(items, workspaceRooms), groupByKind(items), items);
	}

	/** 워크스페이스 방 순서, 지금은 없는 방(가져온 당시 스냅샷), 미분류 순서다. 미분류는 품목이 없어도 둔다. */
	private static List<RoomGroup> groupByRoom(List<Item> items, List<Room> workspaceRooms) {
		Map<String, String> names = new LinkedHashMap<>();
		workspaceRooms.forEach(room -> names.putIfAbsent(room.id(), room.name()));
		int availableCount = names.size();
		items.stream().filter(item -> item.roomId() != null)
			.forEach(item -> names.putIfAbsent(item.roomId(), item.roomName()));

		List<RoomGroup> groups = new ArrayList<>();
		int index = 0;
		for (Map.Entry<String, String> room : names.entrySet()) {
			List<Item> inRoom = items.stream().filter(item -> room.getKey().equals(item.roomId())).toList();
			groups.add(new RoomGroup(room.getKey(), room.getKey(), room.getValue(), false, index++ < availableCount,
				summarize(inRoom), groupByKind(inRoom)));
		}
		List<Item> unclassified = items.stream().filter(item -> item.roomId() == null).toList();
		groups.add(new RoomGroup(UNCLASSIFIED_KEY, null, UNCLASSIFIED_NAME, true, false,
			summarize(unclassified), groupByKind(unclassified)));
		return groups;
	}

	/** 종류 필터가 흔들리지 않도록 품목이 없는 종류도 항상 돌려준다. */
	private static List<KindGroup> groupByKind(List<Item> items) {
		return Arrays.stream(MovingItemKind.values())
			.map(kind -> new KindGroup(kind,
				summarize(items.stream().filter(item -> item.kind() == kind).toList())))
			.toList();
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
				volume = volume.add(Objects.requireNonNull(item.volumeM3()));
			}
			else {
				unestimated++;
			}
		}
		return new Summary(items.size(), included, items.size() - included, unestimated, quantity,
			MovingVolume.plain(volume));
	}
}
