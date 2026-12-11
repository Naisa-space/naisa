package com.naisa.domain.member.domain;

/** 참여자의 역할이 바뀌었거나 참여자가 빠졌다. 열려 있는 공동 편집 연결이 새 권한을 바로 받게 한다. */
public record MemberAccessChanged(Long projectId) {
}
