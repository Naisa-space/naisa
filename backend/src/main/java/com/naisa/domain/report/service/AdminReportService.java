package com.naisa.domain.report.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.admin.service.AdminAuditService;
import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.domain.report.repository.ServiceReportRepository;
import com.naisa.domain.report.service.AdminReportDetail.Company;
import com.naisa.domain.report.service.AdminReportDetail.Party;
import com.naisa.domain.review.service.ModeratedReview;
import com.naisa.domain.review.service.ReviewModerationService;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 관리자의 신고 조회와 처리. 처리 결과만 기록하며 리뷰 숨김·업체 이용 정지 같은 조치는 각 기능에서 따로 한다.
 */
@Service
@RequiredArgsConstructor
public class AdminReportService {

	private final ServiceReportRepository repository;
	private final UserService userService;
	private final AdminAuditService auditService;
	private final PartnerDirectoryService directoryService;
	private final ReviewModerationService reviewService;

	@Transactional(readOnly = true)
	public AdminPage<AdminReportSummary> list(Long adminId, Filter filter, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return AdminPage.of(repository.findAll(filter, size, (long) page * size), page, size, repository.count(filter));
	}

	/** 목록 조건. 비운 조건은 보지 않는다. */
	public record Filter(ReportStatus status, ReportTargetType targetType, Long targetId, AdminReportBasis basis,
		AdminPeriod period) {
	}

	@Transactional(readOnly = true)
	public AdminReportDetail get(Long adminId, Long reportId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return detail(repository.findById(reportId).orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND)));
	}

	/**
	 * 신고를 처리한다. 신고 행을 잠근 뒤 판단해 여러 관리자가 동시에 처리해도 한 번만 바뀐다.
	 * 이미 같은 결과로 처리했으면 처음 결과를 그대로 돌려주고, 다른 결과면 409다. 이력은 실제로 바뀔 때만 남긴다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AdminReportDetail handle(Long adminId, Long reportId, ReportStatus result, String reason) {
		userService.requireRole(adminId, UserRole.ADMIN);
		if (result == ReportStatus.RECEIVED) throw new BusinessException(ErrorCode.INVALID_INPUT, "처리 결과를 골라 주세요.");
		String text = ReportText.clean(reason);
		if (text == null) throw new BusinessException(ErrorCode.INVALID_INPUT, "처리 사유를 입력해 주세요.");
		ServiceReport report = repository.lock(reportId)
			.orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
		if (report.status() == result) return detail(report);
		if (report.status() != ReportStatus.RECEIVED
			|| repository.handle(reportId, result, adminId, text, ReportService.now()) != 1) {
			throw new BusinessException(ErrorCode.REPORT_STATE_CONFLICT);
		}
		auditService.record(adminId, result == ReportStatus.RESOLVED ? AdminAuditLog.Action.REPORT_RESOLVE
			: AdminAuditLog.Action.REPORT_DISMISS, AdminAuditLog.TARGET_REPORT, reportId, report.targetUserId(),
			report.status().name(), result.name(), null, null, text);
		return detail(repository.findById(reportId).orElseThrow());
	}

	private AdminReportDetail detail(ServiceReport report) {
		ModeratedReview review = report.targetType() == ReportTargetType.REVIEW
			? reviewService.find(report.targetId()).orElse(null) : null;
		Long companyId = report.targetType() == ReportTargetType.COMPANY ? report.targetId()
			: review == null ? null : review.companyId();
		Company company = companyId == null ? null
			: new Company(companyId, directoryService.findNames(List.of(companyId)).get(companyId));
		return new AdminReportDetail(report.id(), report.targetType(), report.targetId(), party(report.reporterId()),
			party(report.targetUserId()), company, review, report.targetSnapshot(), report.matchId(), report.reason(),
			report.detail(), report.status(), report.handledBy() == null ? null : party(report.handledBy()),
			report.handleReason(), report.handledAt(), report.createdAt(),
			auditService.history(AdminAuditLog.TARGET_REPORT, report.id()));
	}

	private Party party(Long userId) {
		return new Party(userId, userService.getUser(userId).getDisplayName());
	}
}
