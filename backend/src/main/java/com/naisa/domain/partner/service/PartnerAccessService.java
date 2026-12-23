package com.naisa.domain.partner.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 요청마다 확인하는 업체의 현재 이용 가능 여부. 토큰에는 업체 상태가 없으므로, 정지 전에 발급된 토큰으로 와도
 * 지금 DB 상태로 판단한다. 해제하면 다음 요청부터 다시 열린다.
 */
@Service
@RequiredArgsConstructor
public class PartnerAccessService {

	private final MovingCompanyRepository companyRepository;

	/** A draft or suspended company also participates in the withdrawal check. */
	@Transactional
	public void lockForWithdrawal(Long userId) {
		companyRepository.lockByManager(userId);
	}

	/** 승인되고 서비스 이용 중인 업체의 관리 회원이면 true */
	@Transactional(readOnly = true)
	public boolean isOperable(Long userId) {
		return companyRepository.findByManager(userId).map(MovingCompany::operable).orElse(false);
	}

	/**
	 * 로그인한 회원의 업체. 업체 ID를 요청에서 받지 않고 여기서만 정한다.
	 * 경로 권한(/api/partner/**)과 별개로 유스케이스에서 한 번 더 확인한다.
	 */
	@Transactional(readOnly = true)
	public OperablePartner requireOperable(Long userId) {
		return check(companyRepository.findByManager(userId));
	}

	/** 업체 행을 잠그고 확인한다. 커밋할 때까지 이용 정지·영업 상태·지역 변경과 같은 업체의 다른 제출이 기다린다. */
	@Transactional
	public OperablePartner lockOperable(Long userId) {
		return check(companyRepository.lockByManager(userId));
	}

	private static OperablePartner check(Optional<MovingCompany> found) {
		MovingCompany company = found.filter(item -> item.approvalStatus() == PartnerApprovalStatus.APPROVED)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_ROLE_REQUIRED));
		if (!company.operable()) throw new BusinessException(ErrorCode.PARTNER_SUSPENDED);
		return new OperablePartner(company.id(), company.name());
	}

	public record OperablePartner(Long id, String name) {
	}
}
