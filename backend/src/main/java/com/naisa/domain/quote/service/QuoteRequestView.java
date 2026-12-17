package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.ParkingCondition;
import com.naisa.domain.quote.domain.PreferredTime;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;

/** 프로젝트 참여자가 보는 견적 요청. 상세 주소·연락처는 업체에 공개하지 않는다(이후 단계 열람 정책). */
public record QuoteRequestView(
	Long id,
	Long projectId,
	Long createdBy,
	QuoteRequestStatus status,
	Long previousRequestId,
	QuoteLocation origin,
	QuoteLocation destination,
	QuoteSiteCondition originCondition,
	QuoteSiteCondition destinationCondition,
	QuoteSchedule schedule,
	QuoteServiceSelection services,
	String memo,
	boolean includeInventory,
	boolean attachLayout,
	Long layoutVersionId,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {

	static QuoteRequestView of(QuoteRequest request, List<String> serviceOptions) {
		return new QuoteRequestView(request.getId(), request.getProjectId(), request.getCreatedBy(),
			request.getStatus(), request.getPreviousRequestId(),
			new QuoteLocation(request.getFromPostalCode(), request.getFromAddress(), request.getFromAddressDetail(),
				request.getFromRegion()),
			new QuoteLocation(request.getToPostalCode(), request.getToAddress(), request.getToAddressDetail(),
				request.getToRegion()),
			new QuoteSiteCondition(request.getFromFloor(), request.getFromElevator(), parking(request.getFromParking())),
			new QuoteSiteCondition(request.getToFloor(), request.getToElevator(), parking(request.getToParking())),
			new QuoteSchedule(request.getMoveDate(), request.getPreferredTime() == null ? null
				: PreferredTime.valueOf(request.getPreferredTime())),
			new QuoteServiceSelection(request.getMoveType(), serviceOptions), request.getMemo(),
			request.isIncludeInventory(), request.isAttachLayout(), request.getLayoutVersionId(),
			request.getCreatedAt(), request.getUpdatedAt());
	}

	private static ParkingCondition parking(String value) {
		return value == null ? null : ParkingCondition.valueOf(value);
	}
}
