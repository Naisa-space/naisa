package com.naisa.domain.quote.service;

import com.naisa.domain.review.domain.CompanyRating;

/**
 * 요청자에게 보여 주는 견적 업체. 사업자 번호·연락처·담당자·심사 정보는 담지 않는다.
 * {@code id}로 업체 프로필을 연다. {@code rating}은 남아 있는 리뷰의 평균이며 리뷰가 없으면 null(평점 없음)이다.
 */
public record OfferCompany(Long id, String name, Double rating, long reviewCount) {

	static OfferCompany of(Long id, String name, CompanyRating rating) {
		return new OfferCompany(id, name, rating.average(), rating.reviewCount());
	}
}
