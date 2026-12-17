package com.naisa.domain.partner.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.domain.partner.repository.CompanyOfferingRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 업체의 서비스 가능 지역과 제공 서비스. 저장은 보낸 목록으로 전체 교체한다. */
@Service
@RequiredArgsConstructor
public class PartnerOfferingService {

	private static final Set<String> REGION_CODES =
		Arrays.stream(ServiceRegion.values()).map(Enum::name).collect(Collectors.toUnmodifiableSet());

	private final PartnerProfileService profileService;
	private final CompanyOfferingRepository offeringRepository;

	/** 서비스 가능 지역(시·도 코드). 빈 목록이면 아직 정하지 않은 것이다. 알 수 없는 코드는 400이다. */
	@Transactional
	public PartnerProfile updateRegions(Long userId, List<String> codes) {
		List<String> regions = validate(codes, REGION_CODES, "서비스 지역");
		MovingCompany company = profileService.lockOperable(userId);
		offeringRepository.deleteRegions(company.id());
		if (!regions.isEmpty()) offeringRepository.insertRegions(company.id(), regions);
		return profileService.getMine(userId);
	}

	/** 제공 이사 유형과 부가 서비스. 각 목록의 코드는 해당 분류에 속해야 한다. */
	@Transactional
	public PartnerProfile updateServices(Long userId, List<String> moveTypes, List<String> serviceOptions) {
		List<String> types = validate(moveTypes, codesOf(MovingServiceType.Category.MOVE_TYPE), "이사 유형");
		List<String> options = validate(serviceOptions, codesOf(MovingServiceType.Category.SERVICE_OPTION), "부가 서비스");
		MovingCompany company = profileService.lockOperable(userId);
		offeringRepository.deleteServices(company.id());
		List<String> all = new ArrayList<>(types);
		all.addAll(options);
		if (!all.isEmpty()) offeringRepository.insertServices(company.id(), all);
		return profileService.getMine(userId);
	}

	private static Set<String> codesOf(MovingServiceType.Category category) {
		return Arrays.stream(MovingServiceType.values()).filter(type -> type.category() == category)
			.map(Enum::name).collect(Collectors.toUnmodifiableSet());
	}

	static List<String> validate(List<String> codes, Set<String> allowed, String field) {
		if (codes == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + " 목록이 필요합니다.");
		}
		Set<String> unique = new LinkedHashSet<>();
		for (String code : codes) {
			if (code == null || !allowed.contains(code)) {
				throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 " + field + " 코드입니다.");
			}
			unique.add(code);
		}
		return List.copyOf(unique);
	}
}
