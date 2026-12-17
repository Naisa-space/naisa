package com.naisa.domain.quote.service;

/**
 * 출발지·도착지. 우편번호·도로명 기본 주소·상세 주소와 업체 필터에 쓰는 지역 코드(시·도).
 * 상세 주소는 매칭 확정 전에는 업체에 공개하지 않는다(이후 단계 열람 정책).
 */
public record QuoteLocation(String postalCode, String address, String addressDetail, String regionCode) {

	/** 형식을 확인하고 정리한 값 */
	QuoteLocation normalized() {
		return new QuoteLocation(QuoteInput.postalCode(postalCode), QuoteInput.optionalText(address, 255, "주소"),
			QuoteInput.optionalText(addressDetail, 100, "상세 주소"), QuoteInput.regionCode(regionCode));
	}
}
