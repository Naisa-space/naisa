package com.naisa.domain.quote.domain;

import java.util.Arrays;
import java.util.List;

/**
 * 매칭 상태(docs/02_MVP_SCOPE.md의 상태에 이사 진행 {@code IN_PROGRESS}를 더함).
 *
 * <pre>
 * PENDING ──업체 수락──▶ CONFIRMED ──이사 시작──▶ IN_PROGRESS ──이사 완료──▶ COMPLETED
 *    │                     │   ▲
 *    │                 취소 요청 │ 상대가 거절
 *    │                     ▼   │
 *    │               CANCEL_PENDING ──상대가 수락──▶ CANCELLED
 *    ├──업체 거절──▶ REJECTED
 *    ├──선택 취소──▶ CANCELLED
 *    └──견적 만료·철회──▶ EXPIRED
 * </pre>
 */
public enum MatchState {
	PENDING(true, false),
	CONFIRMED(true, true),
	CANCEL_PENDING(true, true),
	IN_PROGRESS(true, true),
	/** 이사를 마쳤다. 프로젝트의 이사가 끝났으므로 다른 업체를 고를 수 없다. */
	COMPLETED(true, true),
	REJECTED(false, false),
	CANCELLED(false, false),
	EXPIRED(false, false);

	private final boolean occupying;
	private final boolean contactOpen;

	MatchState(boolean occupying, boolean contactOpen) {
		this.occupying = occupying;
		this.contactOpen = contactOpen;
	}

	/** 프로젝트의 매칭 자리를 차지하는지. 프로젝트마다 하나만 둔다. */
	public boolean occupying() {
		return occupying;
	}

	/** 확정 당사자에게 연락처·상세 주소·현장 배치도를 여는지. 취소가 확정되면 닫힌다. */
	public boolean contactOpen() {
		return contactOpen;
	}

	public static List<MatchState> occupyingStates() {
		return Arrays.stream(values()).filter(MatchState::occupying).toList();
	}
}
