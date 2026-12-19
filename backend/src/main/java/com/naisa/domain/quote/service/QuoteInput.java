package com.naisa.domain.quote.service;

import java.util.Arrays;

import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 견적 요청 입력값 정리. 작성 중에는 비워 둘 수 있고, 값이 있으면 형식을 확인한다. 필수 여부는 게시 때 본다. */
final class QuoteInput {

	private QuoteInput() {
	}

	/** 비우면 null. 앞뒤 공백을 지운다. */
	static String optionalText(String value, int max, String field) {
		String trimmed = value == null ? "" : value.strip();
		if (trimmed.isEmpty()) return null;
		if (trimmed.length() > max) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) " + max + "자 이하로 입력해 주세요.");
		}
		return trimmed;
	}

	/** 도로명 우편번호(국가기초구역번호) 5자리 */
	static String postalCode(String value) {
		String code = optionalText(value, 5, "우편번호");
		if (code != null && !code.matches("\\d{5}")) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "우편번호는 숫자 5자리입니다.");
		}
		return code;
	}

	/** 13단계 서비스 지역 코드(시·도). 업체 필터에 이 코드만 쓴다. */
	static String regionCode(String value) {
		String code = optionalText(value, 16, "지역 코드");
		if (code != null && Arrays.stream(ServiceRegion.values()).noneMatch(region -> region.name().equals(code))) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 지역 코드입니다.");
		}
		return code;
	}
}
