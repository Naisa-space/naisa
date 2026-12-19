package com.naisa.domain.quote.service;

import com.naisa.domain.quote.domain.VehicleSize;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 견적에 포함된 차량과 작업 인원 */
public record OfferTransport(VehicleSize vehicleSize, int vehicleCount, int crewCount) {

	static final int MAX_VEHICLES = 10;
	static final int MAX_CREW = 30;

	OfferTransport validated() {
		if (vehicleSize == null) throw new BusinessException(ErrorCode.INVALID_INPUT, "차량 규모를 골라 주세요.");
		if (vehicleCount < 1 || vehicleCount > MAX_VEHICLES) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "차량은 1대 이상 " + MAX_VEHICLES + "대 이하여야 합니다.");
		}
		if (crewCount < 1 || crewCount > MAX_CREW) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "작업 인원은 1명 이상 " + MAX_CREW + "명 이하여야 합니다.");
		}
		return this;
	}
}
