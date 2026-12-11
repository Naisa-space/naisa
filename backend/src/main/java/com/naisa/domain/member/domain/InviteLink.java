package com.naisa.domain.member.domain;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.regex.Pattern;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 프로젝트마다 하나인 협업자 초대 링크. 링크를 받은 사람은 {@code role}로 참여한다.
 * 비밀번호 해시가 있으면 4자리 비밀번호를 맞혀야 참여할 수 있다.
 */
public record InviteLink(Long projectId, String code, ProjectRole role, String passwordHash, LocalDateTime updatedAt) {

	private static final SecureRandom RANDOM = new SecureRandom();
	/** 16바이트(128비트)를 패딩 없는 base64url로 쓰면 22자다. */
	private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9_-]{22}$");
	private static final Pattern PASSWORD = Pattern.compile("^\\d{4}$");

	public boolean passwordRequired() {
		return passwordHash != null;
	}

	public static String newCode() {
		byte[] bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static boolean isCode(String code) {
		return code != null && CODE.matcher(code).matches();
	}

	/** 초대로 줄 수 있는 역할은 편집과 보기뿐이다. 소유자는 프로젝트를 만든 사람 한 명이다. */
	public static ProjectRole requireMemberRole(ProjectRole role) {
		if (role != ProjectRole.EDITOR && role != ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "역할은 EDITOR 또는 VIEWER여야 합니다.");
		}
		return role;
	}

	public static String requirePassword(String password) {
		if (password == null || !PASSWORD.matcher(password).matches()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "비밀번호는 숫자 4자리여야 합니다.");
		}
		return password;
	}
}
