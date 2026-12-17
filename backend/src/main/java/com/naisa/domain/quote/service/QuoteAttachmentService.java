package com.naisa.domain.quote.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.moving.service.MovingInventoryService;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

import lombok.RequiredArgsConstructor;

/** 견적 요청 첨부(이삿짐·배치도). 이삿짐은 12단계 목록 서비스를 통해 같은 프로젝트에서만 읽는다. */
@Service
@RequiredArgsConstructor
public class QuoteAttachmentService {

	private final QuoteRequestService requestService;
	private final MovingInventoryService inventoryService;
	private final QuoteSnapshotService snapshotService;

	/** 작성 중이면 지금 이삿짐, 게시 뒤에는 고정본, 첨부하지 않기로 했으면 null */
	@Transactional(readOnly = true)
	public QuoteInventory inventory(Long projectId, Long requestId, Long userId) {
		QuoteRequest request = requestService.findVisible(projectId, requestId, userId);
		if (!request.isIncludeInventory()) return null;
		if (request.getStatus() == QuoteRequestStatus.DRAFT) {
			return QuoteInventory.from(inventoryService.getInventory(projectId, userId), true, null);
		}
		// 게시 뒤에는 그 시점 고정본만 보여 준다. 원본 목록이 바뀌어도 같다.
		return snapshotService.readInventory(request.getInventorySnapshot());
	}

	/**
	 * 작성 중이면 지금 배치, 게시 뒤에는 고정한 저장 버전, 첨부하지 않기로 했으면 null.
	 * 워크스페이스를 연 적 없는 프로젝트는 빈 배치를 만들어 열기 때문에 읽기 전용 트랜잭션으로 두지 않는다.
	 */
	@Transactional
	public QuoteLayout layout(Long projectId, Long requestId, Long userId) {
		QuoteRequest request = requestService.findVisible(projectId, requestId, userId);
		if (!request.isAttachLayout()) return null;
		if (request.getStatus() == QuoteRequestStatus.DRAFT) return snapshotService.currentLayout(projectId, userId);
		return request.getLayoutVersionId() == null ? null
			: snapshotService.readLayout(projectId, userId, request.getLayoutVersionId());
	}
}
