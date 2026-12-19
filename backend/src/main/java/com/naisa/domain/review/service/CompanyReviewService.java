package com.naisa.domain.review.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.review.domain.CompanyReview;
import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.domain.review.repository.CompanyReviewRepository.NewReview;
import com.naisa.domain.review.repository.CompanyReviewRepository.ReviewedMatch;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 요청자가 이사를 마친 매칭에 남기는 업체 리뷰 */
@Service
@RequiredArgsConstructor
public class CompanyReviewService {

	private final ProjectService projectService;
	private final CompanyReviewRepository reviewRepository;

	/** 프로젝트 참여자가 보는 매칭의 리뷰 */
	@Transactional(readOnly = true)
	public MatchReview getOfMatch(Long projectId, Long matchId, Long userId) {
		boolean owner = projectService.getProject(projectId, userId).role() == ProjectRole.OWNER;
		ReviewedMatch match = findMatch(projectId, matchId);
		return reviewRepository.findByMatch(matchId)
			.map(review -> new MatchReview(ReviewView.of(review), false, review.authorId().equals(userId)))
			.orElseGet(() -> new MatchReview(null, owner && match.completed(), false));
	}

	/**
	 * 작성. 그 매칭의 요청자(프로젝트 OWNER)가 이사 완료 뒤 한 번만 쓴다. 업체는 요청이 아니라 매칭에서 정한다.
	 * 동시에 보내도 UK(match_id)가 하나만 남기고 나머지는 409다.
	 */
	@Transactional
	public ReviewView write(Long projectId, Long matchId, Long userId, ReviewInput input) {
		if (projectService.getProject(projectId, userId).role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "견적을 요청한 프로젝트 소유자만 리뷰를 쓸 수 있습니다.");
		}
		ReviewInput review = input.validated();
		ReviewedMatch match = findMatch(projectId, matchId);
		if (!match.completed()) throw new BusinessException(ErrorCode.REVIEW_NOT_COMPLETED);
		NewReview row = new NewReview();
		row.matchId = matchId;
		row.companyId = match.companyId();
		row.authorId = userId;
		row.rating = review.rating();
		row.content = review.content();
		row.now = now();
		try {
			reviewRepository.insert(row);
		}
		catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.REVIEW_EXISTS);
		}
		return ReviewView.of(find(row.id));
	}

	/** 수정(작성자). 평점과 본문을 함께 바꾼다. 작성일과 업체 답변은 그대로다. */
	@Transactional
	public ReviewView update(Long reviewId, Long userId, ReviewInput input) {
		ReviewInput review = input.validated();
		requireAuthor(reviewId, userId);
		if (reviewRepository.update(reviewId, userId, review.rating(), review.content(), now()) != 1) {
			throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
		}
		return ReviewView.of(find(reviewId));
	}

	/** 삭제(작성자). 업체 답변도 함께 없어지며, 같은 매칭에 새 리뷰를 쓸 수 있다. */
	@Transactional
	public void delete(Long reviewId, Long userId) {
		requireAuthor(reviewId, userId);
		if (reviewRepository.delete(reviewId, userId) != 1) throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
	}

	private void requireAuthor(Long reviewId, Long userId) {
		if (!find(reviewId).authorId().equals(userId)) throw new BusinessException(ErrorCode.REVIEW_FORBIDDEN);
	}

	private CompanyReview find(Long reviewId) {
		return reviewRepository.findById(reviewId).orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
	}

	private ReviewedMatch findMatch(Long projectId, Long matchId) {
		return reviewRepository.findMatch(projectId, matchId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
	}
}
