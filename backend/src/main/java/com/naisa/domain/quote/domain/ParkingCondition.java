package com.naisa.domain.quote.domain;

/** 작업 차량 주차 조건 */
public enum ParkingCondition {
	/** 건물 앞·주차장에 작업 차량을 둘 수 있다 */
	AVAILABLE,
	/** 시간·공간 제약이 있다(관리실 협의 등) */
	LIMITED,
	/** 주차할 수 없다(먼 곳에 두고 운반) */
	UNAVAILABLE
}
