package com.naisa.domain.review.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.admin.service.AdminAuditService;
import com.naisa.domain.review.domain.CompanyReview;
import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 신고된 리뷰의 확인과 관리자 처리 */
@Service
@RequiredArgsConstructor
public class ReviewModerationService {

	private final CompanyReviewRepository reviewRepository;
	private final UserService userService;
	private final AdminAuditService auditService;

	/** 작성자가 지웠으면 비어 있다. */
	@Transactional(readOnly = true)
	public Optional<ModeratedReview> find(Long reviewId) {
		return reviewRepository.findById(reviewId).map(ModeratedReview::of);
	}

	/**
	 * 리뷰를 숨긴다. 원본·답변은 그대로 두고 프로필·받은 리뷰·평점 집계에서만 빠진다. 되돌리는 기능은 없다.
	 * 이미 숨긴 리뷰면 처음 사유와 시각을 돌려주고 이력을 더 남기지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ModeratedReview hide(Long adminId, Long reviewId, String reason) {
		userService.requireRole(adminId, UserRole.ADMIN);
		String text = reason.strip();
		boolean changed = reviewRepository.hide(reviewId, adminId, text, CompanyReviewService.now()) == 1;
		CompanyReview review = reviewRepository.findById(reviewId)
			.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		if (changed) {
			auditService.record(adminId, AdminAuditLog.Action.REVIEW_HIDE, AdminAuditLog.TARGET_REVIEW, reviewId,
				review.authorId(), "VISIBLE", "HIDDEN", null, null, text);
		}
		return ModeratedReview.of(review);
	}
}
