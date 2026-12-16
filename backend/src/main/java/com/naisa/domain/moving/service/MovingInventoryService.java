package com.naisa.domain.moving.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.moving.repository.MovingItemRepository;
import com.naisa.domain.moving.domain.MovingItemKind;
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

	@Transactional
	public int importOwnedFurniture(Long projectId, Long userId) {
		requireEditable(projectId, userId);
		LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		int created = 0;
		for (OwnedFurnitureQueryService.OwnedFurniture furniture
			: ownedFurnitureQueryService.findAll(projectId, userId)) {
			created += movingItemRepository.insertOwnedIfAbsent(projectId, furniture.id(),
				furniture.furnitureKind(), furniture.name(), furniture.roomId(), furniture.roomName(),
				furniture.widthMm(), furniture.depthMm(), furniture.heightMm(), userId, now);
		}
		return created;
	}

	@Transactional
	public void setIncluded(Long projectId, Long itemId, Long userId, boolean included) {
		requireEditable(projectId, userId);
		if (movingItemRepository.updateIncluded(projectId, itemId, included,
			LocalDateTime.now(ZoneOffset.UTC)) != 1) {
			throw new BusinessException(ErrorCode.MOVING_ITEM_NOT_FOUND);
		}
	}

	@Transactional
	public void createManual(Long projectId, Long userId, MovingItemKind kind, String name, String roomId,
		int quantity, BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm) {
		requireEditable(projectId, userId);
		if (kind != MovingItemKind.BOX && kind != MovingItemKind.OTHER) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "수동 품목 종류는 BOX 또는 OTHER여야 합니다.");
		}
		String normalizedName = normalizeName(name);
		if (quantity <= 0) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "수량은 1 이상이어야 합니다.");
		}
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
	}

	private static String normalizeName(String name) {
		String normalized = name == null ? "" : name.trim();
		if (normalized.isEmpty() || normalized.length() > 100) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "품목 이름은 1~100자여야 합니다.");
		}
		return normalized;
	}

	private static void validateDimension(BigDecimal dimension) {
		if (dimension != null && dimension.signum() <= 0) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "치수는 0보다 커야 합니다.");
		}
	}

	private void requireEditable(Long projectId, Long userId) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 이삿짐을 바꿀 수 없습니다.");
		}
	}
}
