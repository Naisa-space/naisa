package com.naisa.domain.partner.domain;

/**
 * 업체 가입 승인 상태. 노션 원문의 업체 가입 상태(PENDING·APPROVED·REJECTED·SUSPENDED) 중 SUSPENDED는
 * 승인 결과와 섞이지 않도록 {@link PartnerServiceStatus}로 분리했다. 제출 전 작성 단계로 DRAFT를 더했다.
 *
 * <pre>
 * DRAFT ──제출──▶ PENDING ──승인──▶ APPROVED
 *                    └──반려──▶ REJECTED ──수정 후 재제출──▶ PENDING
 * </pre>
 */
public enum PartnerApprovalStatus {
	/** 신청서를 쓰는 중. 사업자 정보·증빙을 고칠 수 있다. */
	DRAFT,
	/** 제출해 관리자 승인을 기다린다. 신청자는 고칠 수 없다. */
	PENDING,
	/** 승인 완료. 회원에게 PARTNER 역할이 있다. */
	APPROVED,
	/** 반려. 사유를 보고 정보를 고쳐 다시 제출할 수 있다. */
	REJECTED;

	/** 신청자가 사업자 정보·증빙을 고칠 수 있는 상태 */
	public boolean editableByApplicant() {
		return this == DRAFT || this == REJECTED;
	}
}
