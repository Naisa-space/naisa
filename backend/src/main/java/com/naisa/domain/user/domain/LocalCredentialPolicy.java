package com.naisa.domain.user.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 아이디·비밀번호 가입 규칙(#169). 화면(frontend/src/features/local-account/lib/credentialRules.ts)과 같은 규칙이다.
 * 아이디: 영문 소문자로 시작하는 영문 소문자·숫자 4~20자.
 * 비밀번호: 8~64자, 영문 3자 이상, 숫자 1개 이상, 특수문자 1개 이상, 공백 없음.
 */
public final class LocalCredentialPolicy {

	public static final int PASSWORD_MIN = 8;
	public static final int PASSWORD_MAX = 64;
	private static final Pattern LOGIN_ID = Pattern.compile("^[a-z][a-z0-9]{3,19}$");

	private LocalCredentialPolicy() {
	}

	public static boolean isValidLoginId(String loginId) {
		return loginId != null && LOGIN_ID.matcher(loginId).matches();
	}

	/** 지키지 못한 비밀번호 조건. 비어 있으면 통과. */
	public static List<String> passwordViolations(String password) {
		List<String> violations = new ArrayList<>();
		String value = password == null ? "" : password;
		if (value.length() < PASSWORD_MIN || value.length() > PASSWORD_MAX) violations.add("8~64자");
		if (value.chars().filter(c -> (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')).count() < 3) violations.add("영문 3자 이상");
		if (value.chars().noneMatch(c -> c >= '0' && c <= '9')) violations.add("숫자 포함");
		if (value.chars().noneMatch(LocalCredentialPolicy::isSpecial)) violations.add("특수문자 포함");
		if (value.chars().anyMatch(Character::isWhitespace)) violations.add("공백 없음");
		return violations;
	}

	private static boolean isSpecial(int c) {
		return c > 32 && c < 127 && !Character.isLetterOrDigit(c);
	}
}
