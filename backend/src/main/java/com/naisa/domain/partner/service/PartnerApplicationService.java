package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.partner.repository.PartnerDocumentRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 로그인한 회원 본인의 업체 가입 신청. 회원당 신청은 하나이며 역할·승인 상태는 요청으로 받지 않는다. */
@Service
@RequiredArgsConstructor
public class PartnerApplicationService {

	private final UserService userService;
	private final MovingCompanyRepository companyRepository;
	private final PartnerDocumentRepository documentRepository;
	private final TransactionTemplate transaction;

	@Transactional(readOnly = true)
	public Optional<PartnerApplicationView> getMine(Long userId) {
		return companyRepository.findByManager(userId).map(this::view);
	}

	/**
	 * 신청을 시작한다. 이미 있으면 새로 만들지 않고 기존 신청을 돌려준다(재시도·중복 클릭).
	 * 동시에 두 번 와도 manager_id UNIQUE로 하나만 남는다.
	 */
	public PartnerApplicationView start(Long userId, String companyName) {
		UserRole role = userService.findAccess(userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)).role();
		Optional<MovingCompany> existing = companyRepository.findByManager(userId);
		if (existing.isPresent()) {
			return view(existing.get());
		}
		if (role != UserRole.USER) {
			throw new BusinessException(ErrorCode.PARTNER_NOT_APPLICABLE);
		}
		String name = PartnerInput.text(companyName, 100, "업체명");
		try {
			transaction.executeWithoutResult(status -> companyRepository.insertDraft(userId, name, now()));
		}
		catch (DuplicateKeyException exception) {
			// 같은 회원의 다른 요청이 먼저 만들었다. 그 신청을 돌려준다.
		}
		return view(companyRepository.findByManager(userId).orElseThrow());
	}

	PartnerApplicationView view(MovingCompany company) {
		return PartnerApplicationView.of(company, documentRepository.findActive(company.id()));
	}

	static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}
}
