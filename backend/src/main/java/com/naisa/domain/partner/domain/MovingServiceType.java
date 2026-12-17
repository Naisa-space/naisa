package com.naisa.domain.partner.domain;

/** 업체가 제공하는 이사 유형(MOVE_TYPE)과 부가 서비스(SERVICE_OPTION). 화면은 서버가 준 목록으로 그린다. */
public enum MovingServiceType {
	HOME(Category.MOVE_TYPE, "가정 이사"),
	ONE_ROOM(Category.MOVE_TYPE, "원룸·소형 이사"),
	OFFICE(Category.MOVE_TYPE, "사무실 이사"),
	STORAGE(Category.MOVE_TYPE, "보관 이사"),
	LONG_DISTANCE(Category.MOVE_TYPE, "장거리 이사"),
	FULL_PACKING(Category.SERVICE_OPTION, "포장 이사"),
	SEMI_PACKING(Category.SERVICE_OPTION, "반포장 이사"),
	GENERAL(Category.SERVICE_OPTION, "일반 이사"),
	FURNITURE_ASSEMBLY(Category.SERVICE_OPTION, "가구 분해·조립"),
	APPLIANCE_INSTALL(Category.SERVICE_OPTION, "가전 설치"),
	LADDER_TRUCK(Category.SERVICE_OPTION, "사다리차"),
	CLEANING(Category.SERVICE_OPTION, "입주 청소"),
	WASTE_DISPOSAL(Category.SERVICE_OPTION, "폐기물 처리");

	public enum Category { MOVE_TYPE, SERVICE_OPTION }

	private final Category category;
	private final String label;

	MovingServiceType(Category category, String label) {
		this.category = category;
		this.label = label;
	}

	public Category category() {
		return category;
	}

	public String label() {
		return label;
	}
}
