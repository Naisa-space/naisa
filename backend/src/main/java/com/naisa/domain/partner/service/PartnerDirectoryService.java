package com.naisa.domain.partner.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.repository.CompanyOfferingRepository;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository.EligiblePartner;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository.PartnerManager;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 다른 도메인(견적)이 쓰는 업체 찾기. 13·14단계의 승인·이용·영업 상태와 서비스 지역을 그대로 쓴다. */
@Service
@RequiredArgsConstructor
public class PartnerDirectoryService {

	private static final List<String> MOVE_TYPES = Arrays.stream(MovingServiceType.values())
		.filter(type -> type.category() == MovingServiceType.Category.MOVE_TYPE).map(Enum::name).toList();

	private final PartnerDirectoryRepository directoryRepository;
	private final MovingCompanyRepository companyRepository;
	private final CompanyOfferingRepository offeringRepository;

	@Transactional(readOnly = true)
	public List<EligiblePartner> findEligible(String regionCode, String moveType) {
		if (regionCode == null) return List.of();
		return directoryRepository.findEligible(regionCode, moveType, MOVE_TYPES);
	}

	/** 이 업체가 지금 받을 수 있는 요청 범위. 승인·이용·영업 중이 아니면 비어 있다. */
	@Transactional(readOnly = true)
	public PartnerCoverage findCoverage(Long companyId) {
		return companyRepository.findById(companyId)
			.filter(company -> company.operable() && company.businessStatus() == PartnerBusinessStatus.OPEN)
			.map(company -> new PartnerCoverage(offeringRepository.findRegions(companyId),
				offeringRepository.findServices(companyId).stream().filter(MOVE_TYPES::contains).toList()))
			.orElse(PartnerCoverage.NONE);
	}

	/** 업체 ID별 이름. 받은 견적에 표시하며 지금 영업 중인지는 따지지 않는다. */
	@Transactional(readOnly = true)
	public Map<Long, String> findNames(List<Long> companyIds) {
		return companyIds.isEmpty() ? Map.of() : directoryRepository.findNames(companyIds).stream()
			.collect(Collectors.toMap(EligiblePartner::id, EligiblePartner::name));
	}

	/** 업체 ID별 관리 회원. 업체에 알릴 때 쓴다. */
	@Transactional(readOnly = true)
	public Map<Long, Long> findManagers(List<Long> companyIds) {
		return companyIds.isEmpty() ? Map.of() : directoryRepository.findManagers(companyIds).stream()
			.collect(Collectors.toMap(PartnerManager::companyId, PartnerManager::managerId));
	}

	/** 업체 연락처. 매칭이 확정된 요청자인지는 부르는 쪽이 확인한다. */
	@Transactional(readOnly = true)
	public PartnerContact findContact(Long companyId) {
		return companyRepository.findById(companyId)
			.map(company -> new PartnerContact(company.name(), company.representativeName(), company.phone()))
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_NOT_FOUND));
	}

	public record PartnerContact(String name, String representativeName, String phone) {
	}

	/** 회원에게 공개하는 업체 소개. 승인되지 않은 업체는 없는 것으로 답한다. */
	@Transactional(readOnly = true)
	public PublicCompany requirePublic(Long companyId) {
		return companyRepository.findById(companyId)
			.filter(company -> company.approvalStatus() == PartnerApprovalStatus.APPROVED)
			.map(company -> {
				List<String> services = offeringRepository.findServices(companyId);
				return new PublicCompany(companyId, company.name(), company.introduction(),
					offeringRepository.findRegions(companyId),
					PartnerProfile.filter(services, MovingServiceType.Category.MOVE_TYPE),
					PartnerProfile.filter(services, MovingServiceType.Category.SERVICE_OPTION));
			}).orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_NOT_FOUND));
	}

	public record PublicCompany(Long id, String name, String introduction, List<String> regions, List<String> moveTypes,
		List<String> serviceOptions) {
	}

	/** 승인되고 이용 정지가 아닌 업체인지. 휴업 여부는 보지 않는다. */
	@Transactional(readOnly = true)
	public boolean isOperable(Long companyId) {
		return companyRepository.findById(companyId).map(MovingCompany::operable).orElse(false);
	}

	/** 이 업체가 그 요청의 대상인지. 대상 업체 목록({@link #findEligible})으로 판단해 기준이 갈리지 않게 한다. */
	@Transactional(readOnly = true)
	public boolean isEligible(Long companyId, String regionCode, String moveType) {
		return findEligible(regionCode, moveType).stream().anyMatch(partner -> partner.id().equals(companyId));
	}
}
