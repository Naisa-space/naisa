package com.naisa.domain.partner.domain;

/** 운영자가 정하는 서비스 이용 상태. 정지되면 승인 결과는 남지만 업체 기능을 바꿀 수 없다. */
public enum PartnerServiceStatus {
	ACTIVE,
	/** 서비스 이용 정지. 노션 원문의 업체 가입 상태 SUSPENDED에 해당한다. */
	SUSPENDED
}
