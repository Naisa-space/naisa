package com.naisa.domain.partner.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.repository.MovingCompanyRepository;

import lombok.RequiredArgsConstructor;

/**
 * 요청마다 확인하는 업체의 현재 이용 가능 여부. 토큰에는 업체 상태가 없으므로, 정지 전에 발급된 토큰으로 와도
 * 지금 DB 상태로 판단한다. 해제하면 다음 요청부터 다시 열린다.
 */
@Service
@RequiredArgsConstructor
public class PartnerAccessService {

	private final MovingCompanyRepository companyRepository;

	/** 승인되고 서비스 이용 중인 업체의 관리 회원이면 true */
	@Transactional(readOnly = true)
	public boolean isOperable(Long userId) {
		return companyRepository.findByManager(userId).map(MovingCompany::operable).orElse(false);
	}
}
