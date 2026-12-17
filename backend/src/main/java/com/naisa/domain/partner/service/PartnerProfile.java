package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.domain.PartnerServiceStatus;

/**
 * 승인된 업체 회원이 보는 본인 업체 프로필. 사업자등록번호는 승인 후 바꿀 수 없다.
 * {@code editable}이 false면(서비스 이용 정지) 조회만 할 수 있다.
 */
public record PartnerProfile(
	Long id,
	String name,
	String businessNumber,
	String representativeName,
	String phone,
	String businessAddress,
	String introduction,
	PartnerApprovalStatus approvalStatus,
	PartnerBusinessStatus businessStatus,
	PartnerServiceStatus serviceStatus,
	String serviceStatusReason,
	boolean editable,
	List<String> regions,
	List<String> moveTypes,
	List<String> serviceOptions,
	LocalDateTime updatedAt) {

	static PartnerProfile of(MovingCompany company, List<String> regions, List<String> services) {
		return new PartnerProfile(company.id(), company.name(), company.businessNumber(),
			company.representativeName(), company.phone(), company.businessAddress(), company.introduction(),
			company.approvalStatus(), company.businessStatus(), company.serviceStatus(),
			company.serviceStatusReason(), company.operable(), regions, filter(services, MovingServiceType.Category.MOVE_TYPE),
			filter(services, MovingServiceType.Category.SERVICE_OPTION), company.updatedAt());
	}

	private static List<String> filter(List<String> codes, MovingServiceType.Category category) {
		// 저장 뒤 enum에서 빠진 코드는 보여 주지 않는다.
		return codes.stream().filter(code -> Arrays.stream(MovingServiceType.values())
			.anyMatch(type -> type.name().equals(code) && type.category() == category)).toList();
	}
}
