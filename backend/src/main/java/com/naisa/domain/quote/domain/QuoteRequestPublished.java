package com.naisa.domain.quote.domain;

/** 견적 요청이 게시됐다. 게시 트랜잭션 안에서 한 번만 알린다. */
public record QuoteRequestPublished(Long requestId, String moveType, MoveOutline move) {
}
