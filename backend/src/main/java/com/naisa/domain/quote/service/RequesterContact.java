package com.naisa.domain.quote.service;

/** 확정된 업체에게 알리는 요청자 연락처와 출발지·도착지 상세 주소 */
public record RequesterContact(String name, String phone, QuoteLocation origin, QuoteLocation destination) {
}
