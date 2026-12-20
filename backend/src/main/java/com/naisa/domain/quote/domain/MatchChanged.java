package com.naisa.domain.quote.domain;

/**
 * 매칭에 이력이 하나 남았다. {@code type}은 이력과 같은 값({@link #SELECT}, {@link MatchAction}·{@link MatchCloseReason} 이름)이고,
 * {@code actor}는 바꾼 쪽이며 자동으로 만료됐으면 null이다. 이력 ID가 이 변경의 식별자다.
 */
public record MatchChanged(Long eventId, String type, Long matchId, Long projectId, Long companyId, MatchSide actor,
	MoveOutline move) {

	/** 요청자가 업체를 선택했다. */
	public static final String SELECT = "SELECT";
}
