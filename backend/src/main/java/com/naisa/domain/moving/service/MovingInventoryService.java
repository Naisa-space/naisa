package com.naisa.domain.moving.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.moving.repository.MovingItemRepository;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.service.OwnedFurnitureQueryService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MovingInventoryService {

	private final ProjectService projectService;
	private final OwnedFurnitureQueryService ownedFurnitureQueryService;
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

	private void requireEditable(Long projectId, Long userId) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 이삿짐을 바꿀 수 없습니다.");
		}
	}
}
