package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;

/**
 * 매칭의 상태 변경 한 번. {@code type}은 SELECT, 당사자가 한 동작(MatchAction) 또는 자동으로 끝난 이유(MatchCloseReason)다.
 * 유효기간 만료처럼 사람이 하지 않은 변경은 {@code actor}가 null이다. 처리한 회원은 담지 않는다.
 */
public record MatchEvent(String type, MatchState state, MatchSide actor, String reason, LocalDateTime createdAt) {
}
