package com.naisa.domain.moving.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
		// 원본 목록은 가구 ID로 이미 한 번씩만 들어 있다(복제 페이지의 같은 ID는 첫 배치만). 이름·모델로는 합치지 않는다.
		for (OwnedFurnitureQueryService.OwnedFurniture furniture
			: ownedFurnitureQueryService.findAll(projectId, userId)) {
			created += movingItemRepository.insertOwnedIfAbsent(projectId, furniture.id(),
				furniture.furnitureKind(), importedName(furniture), furniture.roomId(), furniture.roomName(),
				importedDimension(furniture.widthMm()), importedDimension(furniture.depthMm()),
				importedDimension(furniture.heightMm()), userId, now);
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

	/** 원본 이름이 비어 있으면 종류 이름을 쓰고, 열 길이를 넘지 않게 자른다. */
	private static String importedName(OwnedFurnitureQueryService.OwnedFurniture furniture) {
		String name = furniture.name() == null || furniture.name().isBlank()
			? (furniture.furnitureKind() == null ? "가구" : furniture.furnitureKind()) : furniture.name().trim();
		return name.length() > 100 ? name.substring(0, 100) : name;
	}

	/**
	 * 원본 치수(mm)를 저장 정밀도(소수 셋째 자리)로 맞춘다. 비어 있거나 범위를 벗어난 값은 미산정(null)으로 둔다.
	 * INSERT IGNORE가 잘못된 값을 경고만 남기고 바꿔 저장하지 않도록 먼저 거른다.
	 */
	private static BigDecimal importedDimension(BigDecimal value) {
		if (value == null) {
			return null;
		}
		BigDecimal scaled = value.setScale(3, RoundingMode.HALF_UP);
		return scaled.signum() > 0 && scaled.compareTo(MAX_DIMENSION_MM) <= 0 ? scaled : null;
	}

	private static void validateQuantity(int quantity) {
		if (quantity <= 0 || quantity > MAX_QUANTITY) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "수량은 1~9,999 사이여야 합니다.");
		}
	}

	private static void validateDimension(BigDecimal dimension) {
		if (dimension != null && (dimension.signum() <= 0
			|| dimension.compareTo(MAX_DIMENSION_MM) > 0
			|| dimension.stripTrailingZeros().scale() > 3)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "치수는 0 초과 1,000,000mm 이하, 소수 셋째 자리까지 입력해야 합니다.");
		}
	}

	/**
	 * 프로젝트 행을 먼저 잠가 같은 프로젝트의 이삿짐 변경을 직렬화한다. 동시에 가져오기를 눌러도 원본 ID UNIQUE와
	 * 함께 한 번만 생성되고, 프로젝트 삭제·공유 관리와 같은 잠금 순서를 사용한다.
	 */
	private void requireEditable(Long projectId, Long userId) {
		projectService.lockActiveProject(projectId);
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 이삿짐을 바꿀 수 없습니다.");
		}
	}

	public static final int MAX_QUANTITY = 9_999;
	private static final BigDecimal MAX_DIMENSION_MM = BigDecimal.valueOf(1_000_000);

	public record ImportResult(int createdCount, MovingInventory inventory) {
	}
}
