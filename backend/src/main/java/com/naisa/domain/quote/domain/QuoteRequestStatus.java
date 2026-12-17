package com.naisa.domain.quote.domain;

/**
 * 견적 요청 상태(docs/02_MVP_SCOPE.md의 OPEN·CLOSED·CANCELLED에 노션의 작성 단계 DRAFT를 더함).
 *
 * <pre>
 * DRAFT ──게시──▶ OPEN ──마감 시각──▶ CLOSED
 *   └──취소──▶ CANCELLED ◀──취소── OPEN, CLOSED
 * 재요청: CLOSED·CANCELLED 요청을 바탕으로 새 DRAFT를 만든다(이전 요청은 그대로 둔다).
 * </pre>
 * 업체 선택·매칭(MATCHING·MATCHED)과 EXPIRED는 이후 단계에서 더한다.
 */
public enum QuoteRequestStatus {
	DRAFT,
	OPEN,
	CLOSED,
	CANCELLED;

	/** 프로젝트에 하나만 둘 수 있는 진행 중 요청 */
	public boolean active() {
		return this == DRAFT || this == OPEN;
	}
}
