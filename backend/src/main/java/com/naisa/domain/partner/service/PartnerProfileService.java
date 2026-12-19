package com.naisa.domain.partner.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.admin.service.AdminAuditService;
import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.domain.PartnerServiceStatus;
import com.naisa.domain.partner.repository.CompanyOfferingRepository;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 업체 회원 본인의 업체. 경로가 아니라 로그인한 회원(manager_id)으로 업체를 찾으므로 다른 업체에 닿지 않는다.
 * PARTNER 역할은 경로(/api/partner/**)에서 확인하고, 여기서는 업체의 승인·이용 상태를 다시 확인한다.
 */
@Service
@RequiredArgsConstructor
public class PartnerProfileService {

	private final MovingCompanyRepository companyRepository;
	private final UserService userService;
	private final AdminAuditService auditService;
	private final CompanyOfferingRepository offeringRepository;

	@Transactional(readOnly = true)
	public PartnerProfile getMine(Long userId) {
		MovingCompany company = findApproved(userId);
		return PartnerProfile.of(company, offeringRepository.findRegions(company.id()),
			offeringRepository.findServices(company.id()));
	}

	@Transactional
	public PartnerProfile updateProfile(Long userId, ProfileInput input) {
		String name = PartnerInput.text(input.name(), 100, "업체명");
		String representative = PartnerInput.text(input.representativeName(), 50, "대표자명");
		String phone = PartnerInput.phone(input.phone());
		String address = PartnerInput.text(input.businessAddress(), 255, "사업장 주소");
		String introduction = PartnerInput.optionalText(input.introduction(), 1000, "업체 소개");
		MovingCompany company = lockOperable(userId);
		companyRepository.updateProfile(company.id(), name, representative, phone, address, introduction,
			PartnerApplicationService.now());
		return getMine(userId);
	}

	/** 영업 상태는 업체가 바꾼다. 승인 결과·서비스 이용 상태는 그대로다. 이용 정지 중에는 바꿀 수 없다. */
	@Transactional
	public PartnerProfile updateBusinessStatus(Long userId, PartnerBusinessStatus status) {
		MovingCompany company = lockOperable(userId);
		companyRepository.updateBusinessStatus(company.id(), status, PartnerApplicationService.now());
		return getMine(userId);
	}

	/**
	 * 서비스 이용 상태는 관리자만 바꾼다(/api/admin/**). 승인된 업체에만 적용하고, 정지할 때는 사유가 필요하다.
	 * 정지해도 승인 결과와 PARTNER 역할은 남아 업체는 프로필을 조회할 수 있지만 바꿀 수는 없다.
	 */
	@Transactional
	public PartnerProfile updateServiceStatus(Long companyId, Long adminId, PartnerServiceStatus status, String reason) {
		userService.requireRole(adminId, UserRole.ADMIN);
		String normalized = status == PartnerServiceStatus.SUSPENDED
			? PartnerInput.text(reason, 500, "정지 사유") : null;
		MovingCompany company = companyRepository.lockById(companyId)
			.filter(found -> found.approvalStatus() == PartnerApprovalStatus.APPROVED)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_NOT_FOUND));
		// 같은 상태로 다시 요청하면 바꾸지 않는다(정지 사유도 처음 것을 유지).
		if (company.serviceStatus() != status) {
			companyRepository.updateServiceStatus(company.id(), status, normalized, PartnerApplicationService.now());
			UserRole role = userService.findAccess(company.managerId()).map(access -> access.role()).orElse(null);
			auditService.record(adminId, status == PartnerServiceStatus.SUSPENDED ? AdminAuditLog.Action.PARTNER_SUSPEND
				: AdminAuditLog.Action.PARTNER_RESUME, AdminAuditLog.TARGET_PARTNER, company.id(), company.managerId(),
				company.serviceStatus().name(), status.name(), role, role, normalized);
		}
		return getMine(company.managerId());
	}

	/** 승인된 본인 업체. PARTNER가 아니면 경로에서 이미 막힌다. */
	MovingCompany findApproved(Long userId) {
		return companyRepository.findByManager(userId)
			.filter(company -> company.approvalStatus() == PartnerApprovalStatus.APPROVED)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_NOT_FOUND));
	}

	/** 바꿀 수 있는 본인 업체를 잠근다. 서비스 이용 정지면 거부한다. */
	MovingCompany lockOperable(Long userId) {
		MovingCompany company = companyRepository.lockByManager(userId)
			.filter(found -> found.approvalStatus() == PartnerApprovalStatus.APPROVED)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_NOT_FOUND));
		if (company.serviceStatus() == PartnerServiceStatus.SUSPENDED) {
			throw new BusinessException(ErrorCode.PARTNER_SUSPENDED);
		}
		return company;
	}

	public record ProfileInput(String name, String representativeName, String phone, String businessAddress,
		String introduction) {
	}
}
