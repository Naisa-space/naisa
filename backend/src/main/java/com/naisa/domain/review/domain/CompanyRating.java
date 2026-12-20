package com.naisa.domain.review.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 업체의 평균 평점과 리뷰 수. 둘 다 지금 남아 있는 리뷰 전체 한 집합에서 구한다.
 * 평균은 소수 첫째 자리까지 반올림하고, 리뷰가 없으면 null(평점 없음)이다.
 */
public record CompanyRating(Double average, long reviewCount) {

	public static final CompanyRating NONE = new CompanyRating(null, 0);

	public static CompanyRating of(long sum, long count) {
		return count == 0 ? NONE : new CompanyRating(
			BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP).doubleValue(), count);
	}
}
