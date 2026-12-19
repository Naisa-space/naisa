package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.admin.service.AdminAuditService;
import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.domain.PartnerReviewEvent;
import com.naisa.domain.partner.domain.PartnerServiceStatus;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.partner.repository.PartnerReviewEventRepository;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 관리자의 업체 가입 심사. 관리자 권한은 경로(/api/admin/**)에서 한 번, 각 유스케이스에서 한 번 더
 * DB의 현재 역할로 확인한다(워크스페이스 역할과 무관).
 * 승인하면 같은 트랜잭션에서 신청 회원의 역할을 USER에서 PARTNER로 바꾼다. 역할은 요청마다 DB에서 읽으므로
 * 기존 Access Token으로도 다음 요청부터, 화면은 토큰 갱신·재로그인 후 /api/users/me로 최신 역할을 받는다.
 * 결정 전에 업체 행을 잠가 승인·반려가 동시에 와도 하나만 반영한다. 같은 결정을 반복하면 현재 결과를 돌려준다.
 */
@Service
@RequiredArgsConstructor
public class PartnerReviewService {

	private final MovingCompanyRepository companyRepository;
	private final PartnerApplicationService applicationService;
	private final UserService userService;
	private final PartnerReviewEventRepository eventRepository;
	private final AdminAuditService auditService;

	/** 관리자 대시보드 집계. 업체 수는 승인된 업체를 이용 상태별로 센다. */
	@Transactional(readOnly = true)
	public Dashboard dashboard(Long adminId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return new Dashboard(companyRepository.countForReview(PartnerApprovalStatus.PENDING),
			companyRepository.countForReview(PartnerApprovalStatus.REJECTED),
			companyRepository.countByServiceStatus(PartnerServiceStatus.ACTIVE),
			companyRepository.countByServiceStatus(PartnerServiceStatus.SUSPENDED));
	}

	@Transactional(readOnly = true)
	/** 상태 필터·검색어(업체명·사업자등록번호)·페이지. 검색어의 하이픈은 지워 번호와 맞춘다. */
	public ReviewPage list(Long adminId, PartnerApprovalStatus status, String keyword, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		if (status == PartnerApprovalStatus.DRAFT) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "작성 중인 신청은 심사 목록에 없습니다.");
		}
		String q = normalizeKeyword(keyword);
		List<ReviewSummary> content = companyRepository.findForReview(status, q, size, (long) page * size).stream()
			.map(ReviewSummary::from).toList();
		long total = companyRepository.countForReview(status, q);
		return new ReviewPage(content, page, size, total, (int) ((total + size - 1) / size));
	}

	@Transactional(readOnly = true)
	public PartnerApplicationView get(Long companyId, Long adminId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return applicationService.view(findSubmitted(companyId));
	}

	/**
	 * 관리자 상세. 신청 내용·증빙 목록(저장 위치 제외)과 신청 회원을 함께 준다.
	 * 증빙 내용은 별도 경로에서 관리자 권한을 다시 확인한 뒤 내려준다.
	 */
	@Transactional(readOnly = true)
	public ReviewDetail detail(Long companyId, Long adminId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		MovingCompany company = findSubmitted(companyId);
		AppUser manager = userService.getUser(company.managerId());
		return new ReviewDetail(applicationService.view(company),
			new Applicant(manager.getId(), manager.getDisplayName(), manager.getEmail(), manager.getRole()),
			eventRepository.findByCompany(companyId));
	}

	private MovingCompany findSubmitted(Long companyId) {
		return companyRepository.findById(companyId)
			.filter(found -> found.approvalStatus() != PartnerApprovalStatus.DRAFT)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
	}

	public record Applicant(Long id, String displayName, String email, UserRole role) {
	}

	/** 관리자 상세. {@code history}는 제출·승인·반려 이력 전체(처리자 ID 포함)다. */
	public record ReviewDetail(PartnerApplicationView application, Applicant applicant,
		List<PartnerReviewEvent> history) {
	}

	@Transactional
	public PartnerApplicationView approve(Long companyId, Long adminId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		MovingCompany company = lockSubmitted(companyId);
		if (company.approvalStatus() == PartnerApprovalStatus.APPROVED) {
			return applicationService.view(company);
		}
		if (company.approvalStatus() != PartnerApprovalStatus.PENDING) {
			throw new BusinessException(ErrorCode.PARTNER_REVIEW_CONFLICT);
		}
		companyRepository.review(companyId, PartnerApprovalStatus.APPROVED, null, adminId,
			PartnerApplicationService.now());
		// 승인과 PARTNER 부여는 같은 트랜잭션이다. 회원 역할이 그사이 바뀌었으면(예: 관리자 지정) 승인도 되돌린다.
		if (!userService.changeRole(company.managerId(), UserRole.USER, UserRole.PARTNER)) {
			throw new BusinessException(ErrorCode.PARTNER_REVIEW_CONFLICT, "일반 회원이 아니어서 업체 권한을 줄 수 없습니다.");
		}
		// 실제로 바뀐 경우에만 이력을 남긴다(같은 승인 반복은 위에서 그대로 돌려준다).
		eventRepository.insert(companyId, PartnerReviewEvent.Type.APPROVED, adminId, null,
			PartnerApplicationService.now());
		auditService.record(adminId, AdminAuditLog.Action.PARTNER_APPROVE, AdminAuditLog.TARGET_PARTNER, companyId,
			company.managerId(), PartnerApprovalStatus.PENDING.name(), PartnerApprovalStatus.APPROVED.name(),
			UserRole.USER, UserRole.PARTNER, null);
		return applicationService.view(companyRepository.findById(companyId).orElseThrow());
	}

	/** 반려 사유는 필수이며 신청자에게 그대로 보인다. 반려된 신청은 정보를 고쳐 다시 제출할 수 있다. */
	@Transactional
	public PartnerApplicationView reject(Long companyId, Long adminId, String reason) {
		userService.requireRole(adminId, UserRole.ADMIN);
		String normalized = PartnerInput.text(reason, 500, "반려 사유");
		MovingCompany company = lockSubmitted(companyId);
		if (company.approvalStatus() == PartnerApprovalStatus.REJECTED) {
			return applicationService.view(company);
		}
		if (company.approvalStatus() != PartnerApprovalStatus.PENDING) {
			throw new BusinessException(ErrorCode.PARTNER_REVIEW_CONFLICT);
		}
		companyRepository.review(companyId, PartnerApprovalStatus.REJECTED, normalized, adminId,
			PartnerApplicationService.now());
		// 반려 사유는 업체 행(마지막 결과)과 이력(모든 결과)에 함께 남긴다. 재신청해도 이력의 사유는 지워지지 않는다.
		eventRepository.insert(companyId, PartnerReviewEvent.Type.REJECTED, adminId, normalized,
			PartnerApplicationService.now());
		UserRole role = userService.findAccess(company.managerId()).map(access -> access.role()).orElse(null);
		auditService.record(adminId, AdminAuditLog.Action.PARTNER_REJECT, AdminAuditLog.TARGET_PARTNER, companyId,
			company.managerId(), PartnerApprovalStatus.PENDING.name(), PartnerApprovalStatus.REJECTED.name(),
			role, role, normalized);
		return applicationService.view(companyRepository.findById(companyId).orElseThrow());
	}

	/** 등록 업체(승인 완료) 목록. 영업·이용 상태를 함께 보여 정지·해제 대상을 고른다. */
	@Transactional(readOnly = true)
	public PartnerPage listPartners(Long adminId, PartnerServiceStatus status, String keyword, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		String q = normalizeKeyword(keyword);
		List<PartnerSummary> content = companyRepository.findPartners(status, q, size, (long) page * size).stream()
			.map(PartnerSummary::from).toList();
		long total = companyRepository.countPartners(status, q);
		return new PartnerPage(content, page, size, total, (int) ((total + size - 1) / size));
	}

	private static String normalizeKeyword(String keyword) {
		if (keyword == null || keyword.isBlank()) return null;
		return keyword.strip().matches("[\\d\\s-]+") ? keyword.replaceAll("[\\s-]", "") : keyword.strip();
	}

	private MovingCompany lockSubmitted(Long companyId) {
		return companyRepository.lockById(companyId)
			.filter(found -> found.approvalStatus() != PartnerApprovalStatus.DRAFT)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
	}

	public record Dashboard(long pendingApplications, long rejectedApplications, long activePartners,
		long suspendedPartners) {
	}

	public record ReviewSummary(Long id, Long managerId, String name, String businessNumber,
		String representativeName, PartnerApprovalStatus approvalStatus, LocalDateTime submittedAt,
		LocalDateTime reviewedAt) {

		static ReviewSummary from(MovingCompany company) {
			return new ReviewSummary(company.id(), company.managerId(), company.name(), company.businessNumber(),
				company.representativeName(), company.approvalStatus(), company.submittedAt(), company.reviewedAt());
		}
	}

	public record PartnerSummary(Long id, Long managerId, String name, String businessNumber,
		PartnerBusinessStatus businessStatus, PartnerServiceStatus serviceStatus, String serviceStatusReason,
		LocalDateTime approvedAt, LocalDateTime updatedAt) {

		static PartnerSummary from(MovingCompany company) {
			return new PartnerSummary(company.id(), company.managerId(), company.name(), company.businessNumber(),
				company.businessStatus(), company.serviceStatus(), company.serviceStatusReason(), company.reviewedAt(),
				company.updatedAt());
		}
	}

	public record PartnerPage(List<PartnerSummary> content, int page, int size, long totalElements, int totalPages) {
	}

	public record ReviewPage(List<ReviewSummary> content, int page, int size, long totalElements, int totalPages) {
	}
}
