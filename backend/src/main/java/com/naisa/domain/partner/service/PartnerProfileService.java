package com.naisa.domain.partner.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerServiceStatus;
import com.naisa.domain.partner.repository.CompanyOfferingRepository;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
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
