package com.naisa.domain.share.domain;

import java.time.LocalDateTime;

/** 저장된 배치도 버전을 가리키는 조회 전용 공유 링크. 토큰 원문은 저장하지 않는다. */
public record LayoutShare(Long id, Long projectId, Long versionId, Long createdBy,
	String tokenHash, LocalDateTime expiresAt, LocalDateTime revokedAt, LocalDateTime createdAt) {

	public boolean expiredAt(LocalDateTime now) {
		return !expiresAt.isAfter(now);
	}

	public boolean revoked() {
		return revokedAt != null;
	}
}
