package com.naisa.domain.moving.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.moving.repository.MovingItemRepository;
import com.naisa.domain.moving.domain.MovingItemKind;
import com.naisa.domain.moving.domain.MovingItem;
import com.naisa.domain.moving.domain.MovingItemSource;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.service.OwnedFurnitureQueryService;
import com.naisa.domain.workspace.service.WorkspaceRoomQueryService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MovingInventoryService {

	private final ProjectService projectService;
	private final OwnedFurnitureQueryService ownedFurnitureQueryService;
	private final WorkspaceRoomQueryService workspaceRoomQueryService;
	private final MovingItemRepository movingItemRepository;

	@Transactional(readOnly = true)
	public MovingInventory getInventory(Long projectId, Long userId) {
		boolean editable = projectService.getProject(projectId, userId).role() != ProjectRole.VIEWER;
		return snapshot(projectId, userId, editable);
	}

	@Transactional
	public ImportResult importOwnedFurniture(Long projectId, Long userId) {
		requireEditable(projectId, userId);
		LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		int created = 0;
		for (OwnedFurnitureQueryService.OwnedFurniture furniture
			: ownedFurnitureQueryService.findAll(projectId, userId)) {
			created += movingItemRepository.insertOwnedIfAbsent(projectId, furniture.id(),
				furniture.furnitureKind(), furniture.name(), furniture.roomId(), furniture.roomName(),
				furniture.widthMm(), furniture.depthMm(), furniture.heightMm(), userId, now);
		}
		return new ImportResult(created, snapshot(projectId, userId, true));
	}

	@Transactional
	public MovingInventory setIncluded(Long projectId, Long itemId, Long userId, boolean included) {
		requireEditable(projectId, userId);
		if (movingItemRepository.updateIncluded(projectId, itemId, included,
			LocalDateTime.now(ZoneOffset.UTC)) != 1) {
			throw new BusinessException(ErrorCode.MOVING_ITEM_NOT_FOUND);
		}
		return snapshot(projectId, userId, true);
	}

	@Transactional
	public MovingInventory createManual(Long projectId, Long userId, MovingItemKind kind, String name, String roomId,
		int quantity, BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm) {
		requireEditable(projectId, userId);
		if (kind != MovingItemKind.BOX && kind != MovingItemKind.OTHER) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "수동 품목 종류는 BOX 또는 OTHER여야 합니다.");
		}
		String normalizedName = normalizeName(name);
		validateQuantity(quantity);
		validateDimension(widthMm);
		validateDimension(depthMm);
		validateDimension(heightMm);
		WorkspaceRoomQueryService.RoomSummary room = roomId == null ? null
			: workspaceRoomQueryService.find(projectId, userId, roomId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MOVING_ROOM_NOT_FOUND));
		LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		movingItemRepository.insertManual(projectId, kind.name(), normalizedName,
			room == null ? null : room.id(), room == null ? null : room.name(), quantity,
			widthMm, depthMm, heightMm, userId, now);
		return snapshot(projectId, userId, true);
	}

	@Transactional
	public MovingInventory update(Long projectId, Long itemId, Long userId, MovingItemKind kind, String name,
		String roomId, int quantity, BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm) {
		requireEditable(projectId, userId);
		MovingItem item = movingItemRepository.find(projectId, itemId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MOVING_ITEM_NOT_FOUND));
		if ((item.source() == MovingItemSource.OWNED_FURNITURE && kind != MovingItemKind.FURNITURE)
			|| (item.source() == MovingItemSource.MANUAL
				&& kind != MovingItemKind.BOX && kind != MovingItemKind.OTHER)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "품목 출처에 맞지 않는 종류입니다.");
		}
		String normalizedName = normalizeName(name);
		validateQuantity(quantity);
		validateDimension(widthMm);
		validateDimension(depthMm);
		validateDimension(heightMm);
		// 방을 바꾸지 않았다면 가져올 때 저장한 방 스냅샷을 유지한다. 워크스페이스에서 방이 지워져도 수정할 수 있다.
		WorkspaceRoomQueryService.RoomSummary room = roomId == null ? null
			: roomId.equals(item.roomId()) ? new WorkspaceRoomQueryService.RoomSummary(item.roomId(), item.roomName())
			: workspaceRoomQueryService.find(projectId, userId, roomId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MOVING_ROOM_NOT_FOUND));
		if (movingItemRepository.updateDetails(projectId, itemId, kind.name(), normalizedName,
			room == null ? null : room.id(), room == null ? null : room.name(), quantity,
			widthMm, depthMm, heightMm, LocalDateTime.now(ZoneOffset.UTC)) != 1) {
			throw new BusinessException(ErrorCode.MOVING_ITEM_NOT_FOUND);
		}
		return snapshot(projectId, userId, true);
	}

	@Transactional
	public MovingInventory delete(Long projectId, Long itemId, Long userId) {
		requireEditable(projectId, userId);
		if (movingItemRepository.softDelete(projectId, itemId, LocalDateTime.now(ZoneOffset.UTC)) != 1) {
			throw new BusinessException(ErrorCode.MOVING_ITEM_NOT_FOUND);
		}
		return snapshot(projectId, userId, true);
	}

	private MovingInventory snapshot(Long projectId, Long userId, boolean editable) {
		List<MovingInventory.Room> rooms = workspaceRoomQueryService.findAll(projectId, userId).stream()
			.map(room -> new MovingInventory.Room(room.id(), room.name()))
			.toList();
		return MovingInventory.of(projectId, editable, movingItemRepository.findAll(projectId), rooms);
	}

	private static String normalizeName(String name) {
		String normalized = name == null ? "" : name.trim();
		if (normalized.isEmpty() || normalized.length() > 100) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "품목 이름은 1~100자여야 합니다.");
		}
		return normalized;
	}

	private static void validateQuantity(int quantity) {
		if (quantity <= 0 || quantity > MAX_QUANTITY) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "수량은 1~9,999 사이여야 합니다.");
		}
	}

	private static void validateDimension(BigDecimal dimension) {
		if (dimension != null && (dimension.signum() <= 0
			|| dimension.compareTo(BigDecimal.valueOf(1_000_000)) > 0
			|| dimension.stripTrailingZeros().scale() > 3)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "치수는 0 초과 1,000,000mm 이하, 소수 셋째 자리까지 입력해야 합니다.");
		}
	}

	private void requireEditable(Long projectId, Long userId) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 이삿짐을 바꿀 수 없습니다.");
		}
	}

	public static final int MAX_QUANTITY = 9_999;

	public record ImportResult(int createdCount, MovingInventory inventory) {
	}
}
