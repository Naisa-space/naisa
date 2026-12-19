package com.naisa.domain.partner.service;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository.EligiblePartner;

import lombok.RequiredArgsConstructor;

/** 다른 도메인(견적)이 쓰는 업체 찾기. 13·14단계의 승인·이용·영업 상태와 서비스 지역을 그대로 쓴다. */
@Service
@RequiredArgsConstructor
public class PartnerDirectoryService {

	private static final List<String> MOVE_TYPES = Arrays.stream(MovingServiceType.values())
		.filter(type -> type.category() == MovingServiceType.Category.MOVE_TYPE).map(Enum::name).toList();

	private final PartnerDirectoryRepository directoryRepository;

	@Transactional(readOnly = true)
	public List<EligiblePartner> findEligible(String regionCode, String moveType) {
		if (regionCode == null) return List.of();
		return directoryRepository.findEligible(regionCode, moveType, MOVE_TYPES);
	}
}
