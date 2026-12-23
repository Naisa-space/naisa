package com.naisa.domain.inquiry.service;

import java.time.LocalDateTime;

/** 접수 결과. 보낸 사람에게는 번호와 접수 시각(UTC)만 돌려준다. */
public record InquiryReceipt(Long id, LocalDateTime createdAt) {
}
