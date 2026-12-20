package com.naisa.domain.quote.service;

import java.util.List;

/** 관리자가 보는 매칭의 진행 이력. 당사자 연락처·주소·현장 배치도와 처리한 회원은 담지 않는다. */
public record AdminMatchDetail(AdminMatchSummary match, MatchCancelRequest cancelRequest, String rejectReason,
	List<MatchEvent> history) {
}
