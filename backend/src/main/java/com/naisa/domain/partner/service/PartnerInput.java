package com.naisa.domain.partner.service;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 업체 입력값 정리. 앞뒤 공백을 지우고 빈 값·길이를 확인한다. */
public final class PartnerInput {

	private PartnerInput() {
	}

	static String text(String value, int max, String field) {
		String trimmed = value == null ? "" : value.trim();
		if (trimmed.isEmpty() || trimmed.length() > max) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) 1~" + max + "자로 입력해 주세요.");
		}
		return trimmed;
	}

	/** 국내 전화번호: 0으로 시작하는 숫자 9~11자리, 하이픈 허용. 하이픈을 넣어 저장한다. */
	public static String phone(String value) {
		String digits = value == null ? "" : value.replaceAll("[\\s-]", "");
		if (!digits.matches("0\\d{8,10}")) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "연락처는 0으로 시작하는 9~11자리 숫자로 입력해 주세요.");
		}
		if (digits.startsWith("02")) {
			return "02-" + digits.substring(2, digits.length() - 4) + "-" + digits.substring(digits.length() - 4);
		}
		return digits.substring(0, 3) + "-" + digits.substring(3, digits.length() - 4) + "-" + digits.substring(digits.length() - 4);
	}

	/** 비우면 null */
	static String optionalText(String value, int max, String field) {
		String trimmed = value == null ? "" : value.trim();
		if (trimmed.isEmpty()) return null;
		if (trimmed.length() > max) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) " + max + "자 이하로 입력해 주세요.");
		}
		return trimmed;
	}
}
