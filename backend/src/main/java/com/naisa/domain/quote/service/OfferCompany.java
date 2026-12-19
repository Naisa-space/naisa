package com.naisa.domain.quote.service;

/**
 * 요청자에게 보여 주는 견적 업체. 사업자 번호·연락처·담당자·심사 정보는 담지 않는다.
 * 업체 평점을 모으는 기능이 아직 없어 {@code rating}은 항상 null(평점 없음)이다.
 */
public record OfferCompany(String name, Double rating) {
}
