package com.naisa.domain.quote.domain;

/** 모집 마감 시각이 지나 요청이 닫혔다. 실제로 닫은 트랜잭션에서 한 번만 알린다. */
public record QuoteRequestClosed(Long requestId, Long projectId, MoveOutline move) {
}
