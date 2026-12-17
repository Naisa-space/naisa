package com.naisa.domain.partner.service;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 업체 입력값 정리. 앞뒤 공백을 지우고 빈 값·길이를 확인한다. */
final class PartnerInput {

	private PartnerInput() {
	}

	static String text(String value, int max, String field) {
		String trimmed = value == null ? "" : value.trim();
		if (trimmed.isEmpty() || trimmed.length() > max) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) 1~" + max + "자로 입력해 주세요.");
		}
		return trimmed;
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
