package com.naisa.domain.partner.domain;

/** 업체가 직접 바꾸는 영업 상태. 바꿔도 가입 승인 결과와 서비스 이용 상태는 그대로다. */
public enum PartnerBusinessStatus {
	/** 영업 중. 이후 단계에서 견적 요청을 받는다. */
	OPEN,
	/** 휴업. 업체 화면과 프로필 관리는 그대로 쓴다. */
	PAUSED
}
