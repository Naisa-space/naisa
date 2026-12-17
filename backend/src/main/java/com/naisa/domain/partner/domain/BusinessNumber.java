package com.naisa.domain.partner.domain;

import java.util.Optional;

/**
 * 사업자등록번호. 숫자 10자리이고 마지막 자리는 국세청 검증번호 규칙을 따른다.
 * 하이픈·공백을 허용해 입력받고 숫자 10자리로 저장한다. 실제 휴·폐업 조회는 하지 않는다(관리자 심사에서 확인).
 */
public final class BusinessNumber {

	private static final int[] WEIGHTS = {1, 3, 7, 1, 3, 7, 1, 3, 5};

	private BusinessNumber() {
	}

	/** 형식과 검증번호가 맞으면 숫자 10자리를 돌려준다. */
	public static Optional<String> normalize(String input) {
		if (input == null) return Optional.empty();
		String digits = input.replaceAll("[\\s-]", "");
		if (!digits.matches("\\d{10}")) return Optional.empty();
		int sum = 0;
		for (int index = 0; index < WEIGHTS.length; index++) {
			sum += (digits.charAt(index) - '0') * WEIGHTS[index];
		}
		sum += (digits.charAt(8) - '0') * 5 / 10;
		int check = (10 - sum % 10) % 10;
		return check == digits.charAt(9) - '0' ? Optional.of(digits) : Optional.empty();
	}

	/** 123-45-67890 형식으로 보여 준다. */
	public static String format(String digits) {
		return digits == null ? null : digits.substring(0, 3) + "-" + digits.substring(3, 5) + "-" + digits.substring(5);
	}
}
