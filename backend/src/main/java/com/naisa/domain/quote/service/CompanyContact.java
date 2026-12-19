package com.naisa.domain.quote.service;

/** 확정된 매칭의 요청자에게 알리는 업체 연락처 */
public record CompanyContact(String companyName, String representativeName, String phone) {
}
