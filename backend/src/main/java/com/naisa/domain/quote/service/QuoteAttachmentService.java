package com.naisa.domain.quote.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.moving.service.MovingInventoryService;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 견적 요청 첨부(이삿짐·배치도). 이삿짐은 12단계 목록 서비스를 통해 같은 프로젝트에서만 읽는다. */
@Service
@RequiredArgsConstructor
public class QuoteAttachmentService {

	private final QuoteRequestService requestService;
	private final MovingInventoryService inventoryService;

	/** 작성 중이면 지금 이삿짐을, 첨부하지 않기로 했으면 null을 돌려준다. */
	@Transactional(readOnly = true)
	public QuoteInventory inventory(Long projectId, Long requestId, Long userId) {
		QuoteRequest request = requestService.findVisible(projectId, requestId, userId);
		if (!request.isIncludeInventory()) return null;
		if (request.getStatus() == QuoteRequestStatus.DRAFT) {
			return QuoteInventory.from(inventoryService.getInventory(projectId, userId), true, null);
		}
		throw new BusinessException(ErrorCode.QUOTE_NOT_FOUND, "게시된 요청의 이삿짐 스냅샷이 없습니다.");
	}
}
