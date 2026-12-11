package com.naisa.domain.workspace.controller;

/** 워크스페이스에 연결한 사용자 */
record Visitor(Long projectId, Long userId, String displayName, java.time.Instant accessExpiresAt) {
}
