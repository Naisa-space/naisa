package com.naisa.domain.review.repository;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.review.domain.CompanyReview;

/** 이사업체 리뷰. 매칭에서는 리뷰를 쓸 수 있는지 판단할 값만 읽는다. */
@Mapper
public interface CompanyReviewRepository {

	/** {@link CompanyReview}의 항목 순서와 같아야 한다. */
	String SELECT = "SELECT id, match_id, company_id, author_id, content, created_at, updated_at FROM company_review ";

	@Select(SELECT + "WHERE match_id = #{matchId}")
	Optional<CompanyReview> findByMatch(Long matchId);
}
