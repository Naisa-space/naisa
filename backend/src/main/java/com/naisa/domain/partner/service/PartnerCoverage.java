package com.naisa.domain.partner.service;

import java.util.List;

/**
 * 업체가 견적 요청을 받을 수 있는 범위. {@link PartnerDirectoryService#findEligible}와 같은 규칙을 업체 쪽에서 본 것이다.
 * 영업 중이 아니거나 서비스 지역이 없으면 {@code regions}가 비고, {@code moveTypes}가 비면 이사 유형을 가리지 않는다.
 */
public record PartnerCoverage(List<String> regions, List<String> moveTypes) {

	public static final PartnerCoverage NONE = new PartnerCoverage(List.of(), List.of());
}
