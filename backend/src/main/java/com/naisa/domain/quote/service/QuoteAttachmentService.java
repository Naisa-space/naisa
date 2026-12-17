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
}
