package com.naisa.domain.review.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.review.repository.CompanyReviewRepository;

import lombok.RequiredArgsConstructor;

/** 신고된 리뷰의 확인과 관리자 처리 */
@Service
@RequiredArgsConstructor
public class ReviewModerationService {

	private final CompanyReviewRepository reviewRepository;

	/** 작성자가 지웠으면 비어 있다. */
	@Transactional(readOnly = true)
	public Optional<ModeratedReview> find(Long reviewId) {
		return reviewRepository.findById(reviewId).map(ModeratedReview::of);
	}
}
