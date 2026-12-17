package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 관리자의 업체 가입 심사. 관리자 권한은 경로(/api/admin/**)에서 DB 역할로 확인한다.
 * 결정 전에 업체 행을 잠가 승인·반려가 동시에 와도 하나만 반영한다. 같은 결정을 반복하면 현재 결과를 돌려준다.
 */
@Service
@RequiredArgsConstructor
public class PartnerReviewService {

	private final MovingCompanyRepository companyRepository;
	private final PartnerApplicationService applicationService;

	@Transactional(readOnly = true)
	public ReviewPage list(PartnerApprovalStatus status, int page, int size) {
		if (status == PartnerApprovalStatus.DRAFT) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "작성 중인 신청은 심사 목록에 없습니다.");
		}
		List<ReviewSummary> content = companyRepository.findForReview(status, size, (long) page * size).stream()
			.map(ReviewSummary::from).toList();
		long total = companyRepository.countForReview(status);
		return new ReviewPage(content, page, size, total, (int) ((total + size - 1) / size));
	}

	@Transactional(readOnly = true)
	public PartnerApplicationView get(Long companyId) {
		MovingCompany company = companyRepository.findById(companyId)
			.filter(found -> found.approvalStatus() != PartnerApprovalStatus.DRAFT)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
		return applicationService.view(company);
	}

	@Transactional
	public PartnerApplicationView approve(Long companyId, Long adminId) {
		MovingCompany company = lockSubmitted(companyId);
		if (company.approvalStatus() == PartnerApprovalStatus.APPROVED) {
			return applicationService.view(company);
		}
		if (company.approvalStatus() != PartnerApprovalStatus.PENDING) {
			throw new BusinessException(ErrorCode.PARTNER_REVIEW_CONFLICT);
		}
		companyRepository.review(companyId, PartnerApprovalStatus.APPROVED, null, adminId,
			PartnerApplicationService.now());
		return applicationService.view(companyRepository.findById(companyId).orElseThrow());
	}

	/** 반려 사유는 필수이며 신청자에게 그대로 보인다. 반려된 신청은 정보를 고쳐 다시 제출할 수 있다. */
	@Transactional
	public PartnerApplicationView reject(Long companyId, Long adminId, String reason) {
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
		return applicationService.view(companyRepository.findById(companyId).orElseThrow());
	}

	private MovingCompany lockSubmitted(Long companyId) {
		return companyRepository.lockById(companyId)
			.filter(found -> found.approvalStatus() != PartnerApprovalStatus.DRAFT)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
	}

	public record ReviewSummary(Long id, Long managerId, String name, String businessNumber,
		String representativeName, PartnerApprovalStatus approvalStatus, LocalDateTime submittedAt,
		LocalDateTime reviewedAt) {

		static ReviewSummary from(MovingCompany company) {
			return new ReviewSummary(company.id(), company.managerId(), company.name(), company.businessNumber(),
				company.representativeName(), company.approvalStatus(), company.submittedAt(), company.reviewedAt());
		}
	}

	public record ReviewPage(List<ReviewSummary> content, int page, int size, long totalElements, int totalPages) {
	}
}
