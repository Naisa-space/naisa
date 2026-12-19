package com.naisa.domain.quote.service;

import java.util.LinkedHashSet;
import java.util.List;

import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 이사 유형 하나와 부가 서비스 여러 개. 선택지는 13단계 업체 설정과 같은 {@link MovingServiceType}이라
 * 업체가 제공하는 서비스와 바로 비교할 수 있다.
 */
public record QuoteServiceSelection(String moveType, List<String> serviceOptions) {

	QuoteServiceSelection validated() {
		if (moveType != null && !isOf(moveType, MovingServiceType.Category.MOVE_TYPE)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 이사 유형입니다.");
		}
		List<String> options = serviceOptions == null ? List.of() : List.copyOf(new LinkedHashSet<>(serviceOptions));
		for (String option : options) {
			if (!isOf(option, MovingServiceType.Category.SERVICE_OPTION)) {
				throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 부가 서비스입니다.");
			}
		}
		return new QuoteServiceSelection(moveType, options);
	}

	private static boolean isOf(String code, MovingServiceType.Category category) {
		for (MovingServiceType type : MovingServiceType.values()) {
			if (type.name().equals(code)) return type.category() == category;
		}
		return false;
	}
}
