package com.naisa.domain.partner.domain;

import java.time.LocalDateTime;

/** 이사업체이자 그 가입 신청. 회원 한 명이 한 업체를 관리한다(manager_id UNIQUE). */
public record MovingCompany(
	Long id,
	Long managerId,
	String name,
	String businessNumber,
	String representativeName,
	String phone,
	String businessAddress,
	String introduction,
	PartnerApprovalStatus approvalStatus,
	PartnerBusinessStatus businessStatus,
	PartnerServiceStatus serviceStatus,
	String rejectionReason,
	String serviceStatusReason,
	LocalDateTime submittedAt,
	LocalDateTime reviewedAt,
	Long reviewedBy,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {

	/** 제출에 필요한 사업자 정보가 모두 있는지 */
	public boolean businessInfoComplete() {
		return businessNumber != null && representativeName != null && phone != null && businessAddress != null;
	}

	/** 업체 기능을 바꿀 수 있는지. 승인되고 이용 정지가 아니어야 한다. */
	public boolean operable() {
		return approvalStatus == PartnerApprovalStatus.APPROVED && serviceStatus == PartnerServiceStatus.ACTIVE;
	}
}
