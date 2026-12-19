package com.naisa.domain.quote.domain;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 요청자가 고른 견적과 업체의 매칭. 열이 많아 MyBatis가 이름으로 채우는 클래스로 둔다.
 * 업체는 견적으로 정해지며 {@code companyId}는 조회할 때 견적에서 읽는다. 시각은 UTC다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MovingMatch {

	private Long id;
	private Long projectId;
	private Long requestId;
	private Long offerId;
	private Long companyId;
	private String selectKey;

	/** 선택할 때 확인한 견적 조건. 이후 견적 원본이 바뀌어도 그대로다. */
	private int offerRevision;
	private long offerTotalWon;
	private LocalDateTime offerValidUntil;
	private String offerContent;

	private MatchState state;
	private Long selectedBy;
	private LocalDateTime selectedAt;

	/** 확정된 업체에게만 알리는 요청자 연락처. 완료 없이 끝나면 지워져 null이다. */
	private String contactName;
	private String contactPhone;

	private LocalDateTime confirmedAt;

	/** 마지막 취소 요청. 거절되면 cancelRejectedAt, 수락되면 cancelApprovedBy가 채워진다. */
	private MatchSide cancelRequestedSide;
	private Long cancelRequestedBy;
	private LocalDateTime cancelRequestedAt;
	private String cancelReason;
	private Long cancelApprovedBy;
	private LocalDateTime cancelRejectedAt;

	private LocalDateTime startedAt;
	private LocalDateTime completedAt;
	private LocalDateTime closedAt;
	private MatchCloseReason closeReason;
	private String rejectReason;
	private LocalDateTime updatedAt;
}
