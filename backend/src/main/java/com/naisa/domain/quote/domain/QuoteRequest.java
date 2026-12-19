package com.naisa.domain.quote.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이사 견적 요청. 열이 많아 MyBatis가 이름으로 채우는 클래스로 둔다.
 * 게시(OPEN) 뒤에는 조건과 첨부(이삿짐 스냅샷·배치 버전)를 바꾸지 않는다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class QuoteRequest {

	private Long id;
	private Long projectId;
	private Long createdBy;
	private String createKey;
	private QuoteRequestStatus status;
	private Long previousRequestId;

	private String fromPostalCode;
	private String fromAddress;
	private String fromAddressDetail;
	private String fromRegion;
	private Integer fromFloor;
	private Boolean fromElevator;
	private String fromParking;

	private String toPostalCode;
	private String toAddress;
	private String toAddressDetail;
	private String toRegion;
	private Integer toFloor;
	private Boolean toElevator;
	private String toParking;

	private LocalDate moveDate;
	private String preferredTime;
	private String moveType;
	private boolean includeInventory;
	private boolean attachLayout;
	private String memo;

	private String inventorySnapshot;
	private Long layoutVersionId;
	private LocalDateTime publishedAt;
	private LocalDateTime closesAt;
	private LocalDateTime cancelledAt;
	private String cancelReason;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
