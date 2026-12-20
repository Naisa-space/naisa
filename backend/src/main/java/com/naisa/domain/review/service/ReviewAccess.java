package com.naisa.domain.review.service;

import org.springframework.stereotype.Component;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.review.domain.CompanyReview;
import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.domain.review.repository.CompanyReviewRepository.ReviewedMatch;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 권한 규칙을 한곳에 모은다. 화면에 알려 주는 canWrite·canEdit과 실제 저장이 같은 규칙을 쓴다.
 * <ul>
 * <li>작성: 이사를 마친 실제 매칭의 요청자(프로젝트 OWNER). 자기가 관리하는 업체에는 쓰지 못한다.</li>
 * <li>수정·삭제: 쓴 사람. 관리자가 숨긴 리뷰는 원본을 남기려고 막는다</li>
 * <li>답변: 리뷰를 받은 업체의 관리 회원(이용 중인 업체)</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class ReviewAccess {

	private final ProjectService projectService;
	private final PartnerAccessService partnerAccessService;
	private final CompanyReviewRepository reviewRepository;

	/** 프로젝트 참여자만 그 프로젝트의 매칭에 닿는다. */
	Viewer viewer(Long projectId, Long matchId, Long userId) {
		boolean owner = projectService.getProject(projectId, userId).role() == ProjectRole.OWNER;
		ReviewedMatch match = reviewRepository.findMatch(projectId, matchId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
		return new Viewer(userId, owner, match);
	}

	CompanyReview requireAuthor(Long reviewId, Long userId) {
		CompanyReview review = reviewRepository.findById(reviewId)
			.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		if (!review.authorId().equals(userId)) throw new BusinessException(ErrorCode.REVIEW_FORBIDDEN);
		if (review.hidden()) throw new BusinessException(ErrorCode.REVIEW_HIDDEN);
		return review;
	}

	/** 답변할 수 있는 업체. 다른 업체의 리뷰는 이 ID를 조건으로 걸러 없는 것으로 답한다. */
	Long requireCompany(Long userId) {
		return partnerAccessService.requireOperable(userId).id();
	}

	/** 매칭을 보는 참여자 */
	record Viewer(Long userId, boolean owner, ReviewedMatch match) {

		boolean canWrite() {
			return owner && !ownCompany() && match.completed();
		}

		boolean wrote(CompanyReview review) {
			return review.authorId().equals(userId);
		}

		/** 리뷰를 받을 업체 ID */
		Long requireWrite() {
			if (!owner) throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "견적을 요청한 프로젝트 소유자만 리뷰를 쓸 수 있습니다.");
			if (ownCompany()) throw new BusinessException(ErrorCode.REVIEW_FORBIDDEN, "본인이 관리하는 업체에는 리뷰를 쓸 수 없습니다.");
			if (!match.completed()) throw new BusinessException(ErrorCode.REVIEW_NOT_COMPLETED);
			return match.companyId();
		}

		private boolean ownCompany() {
			return userId.equals(match.managerId());
		}
	}
}
