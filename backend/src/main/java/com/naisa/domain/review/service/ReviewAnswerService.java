package com.naisa.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.review.domain.ReviewText;
import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 업체가 받은 리뷰와 답변. 업체는 로그인한 회원으로만 정하고, 다른 업체의 리뷰는 없는 것으로 답한다.
 * 이용이 정지된 업체는 조회를 포함한 모든 동작이 막힌다.
 */
@Service
@RequiredArgsConstructor
public class ReviewAnswerService {

	private final PartnerAccessService accessService;
	private final CompanyReviewRepository reviewRepository;

	/** 본인 업체의 리뷰(최근 순). answered를 비우면 전체 */
	@Transactional(readOnly = true)
	public ReviewPage list(Long userId, Boolean answered, int page, int size) {
		Long companyId = accessService.requireOperable(userId).id();
		List<ReviewView> content = reviewRepository.findOfCompany(companyId, answered, size, (long) page * size).stream()
			.map(ReviewView::of).toList();
		return ReviewPage.of(content, page, size, reviewRepository.countOfCompany(companyId, answered));
	}

	/** 답변을 쓰거나 고친다. 리뷰마다 하나이며, 처음 답한 시각은 고쳐도 그대로다. */
	@Transactional
	public ReviewView answer(Long userId, Long reviewId, String answer) {
		String text = ReviewText.require(answer, "답변");
		Long companyId = accessService.requireOperable(userId).id();
		if (reviewRepository.answer(reviewId, companyId, text, userId, CompanyReviewService.now()) != 1) {
			throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
		}
		return reviewRepository.findById(reviewId).map(ReviewView::of).orElseThrow();
	}
}
