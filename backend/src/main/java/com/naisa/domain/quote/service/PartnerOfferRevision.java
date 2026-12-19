package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.OfferChangeType;

/** 업체가 보는 본인 견적의 변경 이력. {@code content}는 그때의 내용 전체다. */
public record PartnerOfferRevision(int revision, OfferChangeType changeType, long totalWon, OfferContent content,
	LocalDateTime createdAt) {
}
