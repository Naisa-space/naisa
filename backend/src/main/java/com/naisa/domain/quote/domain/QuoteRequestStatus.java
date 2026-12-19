package com.naisa.domain.quote.domain;

/**
 * 견적 요청 상태(docs/02_MVP_SCOPE.md의 OPEN·CLOSED·CANCELLED에 노션의 작성 단계 DRAFT를 더함).
 *
 * <pre>
 * DRAFT ──게시──▶ OPEN ──마감 시각──▶ CLOSED
 *   └──취소──▶ CANCELLED ◀──취소── OPEN, CLOSED
 * 재요청: CLOSED·CANCELLED 요청을 바탕으로 새 DRAFT를 만든다(이전 요청은 그대로 둔다).
 * 업체 수락: OPEN·CLOSED ──▶ MATCHED. 확정한 매칭이 취소되면 CANCELLED가 된다.
 * </pre>
 * 업체의 답을 기다리는 동안에는 요청 상태를 바꾸지 않는다. 매칭이 끝나지 않았는지는 moving_match가 나타낸다.
 */
public enum QuoteRequestStatus {
	DRAFT,
	OPEN,
	CLOSED,
	MATCHED,
	CANCELLED;

	/** 프로젝트에 하나만 둘 수 있는 진행 중 요청 */
	public boolean active() {
		return this == DRAFT || this == OPEN;
	}
}
