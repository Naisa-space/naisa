package com.naisa.domain.member.domain;

import java.time.LocalDateTime;

import com.naisa.domain.project.domain.ProjectRole;

/** 참여자 목록의 한 사람. 소유자는 참여한 시각 대신 {@code null}이다. */
public record MemberDetails(Long userId, String displayName, ProjectRole role, LocalDateTime joinedAt) {
}
