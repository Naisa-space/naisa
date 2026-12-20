package com.naisa.domain.quote.domain;

/** 업체가 견적을 처음 냈다. 같은 제출의 재시도에는 다시 알리지 않는다. */
public record OfferSubmitted(Long offerId, Long requestId, Long projectId, Long companyId, long totalWon) {
}
