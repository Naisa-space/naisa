package com.naisa.domain.report.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.service.PartnerMatchService;
import com.naisa.domain.report.repository.ServiceReportRepository;
import com.naisa.domain.report.repository.ServiceReportRepository.NewReport;
import com.naisa.domain.review.service.ModeratedReview;
import com.naisa.domain.review.service.ReviewModerationService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 신고 접수. 신고자는 로그인한 회원으로만 정하고, 대상은 신고자가 실제로 볼 수 있는 것만 받는다.
 * <ul>
 * <li>업체·리뷰: 가입을 마친 회원 누구나(공개 프로필과 리뷰를 보는 범위와 같다)</li>
 * <li>회원: 그 회원에게 선택받은 업체만. 회원 ID 대신 매칭으로 정해 다른 회원을 찾아볼 수 없게 한다</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ReportService {

	private final ServiceReportRepository repository;
	private final PartnerDirectoryService directoryService;
	private final PartnerMatchService matchService;
	private final ReviewModerationService reviewService;

	/** 같은 대상에 낸 신고가 처리 전이면 409다. 동시에 보내도 UK(open_key)가 하나만 남긴다. */
	@Transactional
	public ReportReceipt submit(Long userId, ReportInput input) {
		ReportInput report = input.validated();
		NewReport row = new NewReport();
		row.reporterId = userId;
		row.targetType = report.targetType();
		row.reason = report.reason();
		row.detail = report.detail();
		row.now = now();
		switch (report.targetType()) {
			case COMPANY -> toCompany(row, report.targetId());
			case REVIEW -> toReview(row, report.targetId());
			case MEMBER -> toMember(row, userId, report.matchId());
		}
		if (userId.equals(row.targetUserId)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "본인이나 본인의 업체·리뷰는 신고할 수 없습니다.");
		}
		try {
			repository.insert(row);
		}
		catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.REPORT_DUPLICATE);
		}
		return ReportReceipt.of(repository.findById(row.id).orElseThrow());
	}

	private void toCompany(NewReport row, Long companyId) {
		row.targetId = directoryService.requirePublic(companyId).id();
		row.targetUserId = directoryService.findManagers(List.of(companyId)).get(companyId);
	}

	private void toReview(NewReport row, Long reviewId) {
		ModeratedReview review = reviewService.find(reviewId).filter(found -> found.hiddenAt() == null)
			.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		row.targetId = review.id();
		row.targetUserId = review.authorId();
		row.targetSnapshot = review.content();
	}

	private void toMember(NewReport row, Long userId, Long matchId) {
		row.matchId = matchId;
		row.targetUserId = matchService.requesterOf(userId, matchId);
		row.targetId = row.targetUserId;
	}

	static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
	}
}
