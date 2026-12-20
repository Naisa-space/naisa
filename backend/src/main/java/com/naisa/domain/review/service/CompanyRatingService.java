package com.naisa.domain.review.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.review.domain.CompanyRating;
import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.domain.review.repository.CompanyReviewRepository.RatingRow;

import lombok.RequiredArgsConstructor;

/**
 * 업체 평점 집계. 값을 따로 저장하지 않고 읽을 때마다 리뷰에서 구하므로
 * 작성·수정·삭제·관리자 숨김이 프로필, 견적 비교, 평점순 정렬에 바로 반영된다.
 */
@Service
@RequiredArgsConstructor
public class CompanyRatingService {

	private final CompanyReviewRepository reviewRepository;

	/** 리뷰가 없는 업체도 {@link CompanyRating#NONE}으로 담는다. */
	@Transactional(readOnly = true)
	public Map<Long, CompanyRating> findAll(List<Long> companyIds) {
		List<Long> ids = companyIds.stream().distinct().toList();
		if (ids.isEmpty()) return Map.of();
		Map<Long, CompanyRating> found = reviewRepository.sumRatings(ids).stream()
			.collect(Collectors.toMap(RatingRow::companyId, row -> CompanyRating.of(row.total(), row.reviewCount())));
		return ids.stream().collect(Collectors.toMap(id -> id, id -> found.getOrDefault(id, CompanyRating.NONE)));
	}

	@Transactional(readOnly = true)
	public CompanyRating find(Long companyId) {
		return findAll(List.of(companyId)).get(companyId);
	}
}
