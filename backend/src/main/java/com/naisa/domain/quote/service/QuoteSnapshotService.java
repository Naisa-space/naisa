package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.moving.service.MovingInventoryService;

import lombok.RequiredArgsConstructor;

/**
 * 게시 시점의 첨부를 고정한다. 이삿짐은 이사 대상 품목·치수·수량·미산정 여부와 서버 집계를 JSON으로 복사해 두어,
 * 이후 원본 목록을 고치거나 지워도 게시된 요청의 내용이 바뀌지 않는다.
 * 부르는 쪽(게시)의 트랜잭션 안에서 읽고, 같은 UPDATE로 상태와 함께 저장한다.
 */
@Service
@RequiredArgsConstructor
public class QuoteSnapshotService {

	private final MovingInventoryService inventoryService;
	private final ObjectMapper objectMapper;

	/** 지금 이삿짐을 고정본 JSON으로 만든다. */
	public String captureInventory(Long projectId, Long userId, LocalDateTime capturedAt) {
		return objectMapper.writeValueAsString(
			QuoteInventory.from(inventoryService.getInventory(projectId, userId), false, capturedAt));
	}

	public QuoteInventory readInventory(String snapshot) {
		return snapshot == null ? null : objectMapper.readValue(snapshot, QuoteInventory.class);
	}
}
