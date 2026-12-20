package com.naisa.domain.quote.domain;

/** 확정된 이사의 예정일이 다가왔다. 같은 날 여러 번 알릴 수 있으므로 받는 쪽이 매칭 ID와 이사일로 중복을 거른다. */
public record MoveReminderDue(Long matchId, Long projectId, Long companyId, MoveOutline move) {
}
