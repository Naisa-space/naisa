package com.naisa.domain.review.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.review.repository.CompanyReviewRepository;
import com.naisa.domain.review.repository.CompanyReviewRepository.NewReview;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 요청자가 이사를 마친 매칭에 남기는 업체 리뷰 */
@Service
@RequiredArgsConstructor
public class CompanyReviewService {

	private final ReviewAccess access;
	private final CompanyReviewRepository reviewRepository;

	/** 프로젝트 참여자가 보는 매칭의 리뷰 */
	@Transactional(readOnly = true)
	public MatchReview getOfMatch(Long projectId, Long matchId, Long userId) {
		ReviewAccess.Viewer viewer = access.viewer(projectId, matchId, userId);
		return reviewRepository.findByMatch(matchId)
			.map(review -> review.hidden()
				? new MatchReview(viewer.wrote(review) ? ReviewView.of(review) : null, false, false, true)
				: new MatchReview(ReviewView.of(review), false, viewer.wrote(review), false))
			.orElseGet(() -> new MatchReview(null, viewer.canWrite(), false, false));
	}

	/**
	 * 작성. 그 매칭의 요청자(프로젝트 OWNER)가 이사 완료 뒤 한 번만 쓴다. 업체는 요청이 아니라 매칭에서 정한다.
	 * 동시에 보내도 UK(match_id)가 하나만 남기고 나머지는 409다.
	 */
	@Transactional
	public ReviewView write(Long projectId, Long matchId, Long userId, ReviewInput input) {
		Long companyId = access.viewer(projectId, matchId, userId).requireWrite();
		ReviewInput review = input.validated();
		NewReview row = new NewReview();
		row.matchId = matchId;
		row.companyId = companyId;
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
		return find(row.id);
	}

	/** 수정(작성자). 평점과 본문을 함께 바꾼다. 작성일과 업체 답변은 그대로다. */
	@Transactional
	public ReviewView update(Long reviewId, Long userId, ReviewInput input) {
		access.requireAuthor(reviewId, userId);
		ReviewInput review = input.validated();
		if (reviewRepository.update(reviewId, userId, review.rating(), review.content(), now()) != 1) {
			throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
		}
		return find(reviewId);
	}

	/** 삭제(작성자). 업체 답변도 함께 없어지며, 같은 매칭에 새 리뷰를 쓸 수 있다. */
	@Transactional
	public void delete(Long reviewId, Long userId) {
		access.requireAuthor(reviewId, userId);
		if (reviewRepository.delete(reviewId, userId) != 1) throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
	}

	private ReviewView find(Long reviewId) {
		return reviewRepository.findById(reviewId).map(ReviewView::of)
			.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
	}

	static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
	}
}
