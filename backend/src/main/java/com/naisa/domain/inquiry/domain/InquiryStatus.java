package com.naisa.domain.inquiry.domain;

/** 문의 처리 상태. 처리 완료한 문의도 다시 접수 상태로 돌릴 수 있다. */
public enum InquiryStatus {
	RECEIVED,
	RESOLVED
}
