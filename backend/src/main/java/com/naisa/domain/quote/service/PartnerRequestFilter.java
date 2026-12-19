package com.naisa.domain.quote.service;

import java.time.LocalDate;

import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 업체의 신규 요청 검색 조건. 비운 조건은 보지 않는다. 이사일은 양 끝 날짜를 포함한다(KST 날짜). */
public record PartnerRequestFilter(ServiceRegion fromRegion, ServiceRegion toRegion, LocalDate moveDateFrom,
	LocalDate moveDateTo, MovingServiceType moveType) {

	PartnerRequestFilter validated() {
		if (moveDateFrom != null && moveDateTo != null && moveDateFrom.isAfter(moveDateTo)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이사일 시작은 끝보다 늦을 수 없습니다.");
		}
		if (moveType != null && moveType.category() != MovingServiceType.Category.MOVE_TYPE) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 이사 유형입니다.");
		}
		return this;
	}
}
