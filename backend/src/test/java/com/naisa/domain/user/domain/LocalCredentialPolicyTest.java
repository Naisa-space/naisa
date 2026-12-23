package com.naisa.domain.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LocalCredentialPolicyTest {

	@ParameterizedTest
	@ValueSource(strings = {"abcd", "naisa2026", "a1b2c3d4e5f6g7h8i9j0"})
	void acceptsLowercaseIdsStartingWithLetter(String id) {
		assertThat(LocalCredentialPolicy.isValidLoginId(id)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {"abc", "1abcd", "Abcd", "ab_cd", "demo-user", "a1b2c3d4e5f6g7h8i9j0k", "한글아이디"})
	void rejectsShortUppercaseSymbolOrTooLongIds(String id) {
		assertThat(LocalCredentialPolicy.isValidLoginId(id)).isFalse();
	}

	@Test
	void acceptsPasswordWithoutLeadingUppercase() {
		assertThat(LocalCredentialPolicy.passwordViolations("abc12345!")).isEmpty();
	}

	@Test
	void reportsEachUnmetPasswordRule() {
		assertThat(LocalCredentialPolicy.passwordViolations("ab1!")).containsExactly("8~64자", "영문 3자 이상");
		assertThat(LocalCredentialPolicy.passwordViolations("abcdefgh")).containsExactly("숫자 포함", "특수문자 포함");
		assertThat(LocalCredentialPolicy.passwordViolations("abc 1234!")).containsExactly("공백 없음");
		assertThat(LocalCredentialPolicy.passwordViolations("a".repeat(62) + "1!")).isEmpty();
		assertThat(LocalCredentialPolicy.passwordViolations("a".repeat(63) + "1!")).containsExactly("8~64자");
	}
}
