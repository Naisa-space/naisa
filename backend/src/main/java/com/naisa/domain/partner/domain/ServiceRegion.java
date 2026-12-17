package com.naisa.domain.partner.domain;

/**
 * 서비스 가능 지역. 저장소에 지역 코드 모델이 없어 행정구역 시·도 17곳을 코드로 둔다.
 * 시·군·구 단위가 필요해지면 코드를 늘린다.
 */
public enum ServiceRegion {
	SEOUL("서울특별시"),
	BUSAN("부산광역시"),
	DAEGU("대구광역시"),
	INCHEON("인천광역시"),
	GWANGJU("광주광역시"),
	DAEJEON("대전광역시"),
	ULSAN("울산광역시"),
	SEJONG("세종특별자치시"),
	GYEONGGI("경기도"),
	GANGWON("강원특별자치도"),
	CHUNGBUK("충청북도"),
	CHUNGNAM("충청남도"),
	JEONBUK("전북특별자치도"),
	JEONNAM("전라남도"),
	GYEONGBUK("경상북도"),
	GYEONGNAM("경상남도"),
	JEJU("제주특별자치도");

	private final String label;

	ServiceRegion(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}
}
