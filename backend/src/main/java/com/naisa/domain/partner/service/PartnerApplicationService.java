package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.partner.domain.BusinessNumber;
import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerReviewEvent;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.partner.repository.PartnerDocumentRepository;
import com.naisa.domain.partner.repository.PartnerReviewEventRepository;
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
	private final PartnerReviewEventRepository eventRepository;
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

	/**
	 * 사업자 정보를 저장한다. 작성 중(DRAFT)이거나 반려(REJECTED)된 신청만 고칠 수 있다.
	 * 사업자등록번호는 전체 업체에서 하나만 쓸 수 있다(UNIQUE). 겹치면 409이고, 분쟁은 관리자가 확인한다.
	 */
	public PartnerApplicationView updateBusinessInfo(Long userId, BusinessInfo info) {
		String name = PartnerInput.text(info.name(), 100, "업체명");
		String businessNumber = BusinessNumber.normalize(info.businessNumber())
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT, "사업자등록번호 10자리를 확인해 주세요."));
		String representative = PartnerInput.text(info.representativeName(), 50, "대표자명");
		String phone = PartnerInput.phone(info.phone());
		String address = PartnerInput.text(info.businessAddress(), 255, "사업장 주소");
		String introduction = PartnerInput.optionalText(info.introduction(), 1000, "업체 소개");
		try {
			transaction.executeWithoutResult(status -> {
				MovingCompany company = companyRepository.lockByManager(userId)
					.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
				if (!company.approvalStatus().editableByApplicant()
					|| companyRepository.updateApplication(company.id(), name, businessNumber, representative, phone,
						address, introduction, now()) != 1) {
					throw new BusinessException(ErrorCode.PARTNER_APPLICATION_LOCKED);
				}
			});
		}
		catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.PARTNER_BUSINESS_NUMBER_DUPLICATE);
		}
		return view(companyRepository.findByManager(userId).orElseThrow());
	}

	/**
	 * 심사를 요청한다. 사업자 정보와 사업자등록증이 있어야 하고, 작성 중·반려 상태에서만 제출한다.
	 * 이미 심사 중이면 그대로 돌려준다(중복 클릭). 승인된 신청은 409다.
	 */
	@Transactional
	public PartnerApplicationView submit(Long userId) {
		MovingCompany company = companyRepository.lockByManager(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND));
		if (company.approvalStatus() == PartnerApprovalStatus.PENDING) {
			return view(company);
		}
		if (!company.approvalStatus().editableByApplicant()) {
			throw new BusinessException(ErrorCode.PARTNER_APPLICATION_LOCKED);
		}
		if (!view(company).missing().isEmpty()) {
			throw new BusinessException(ErrorCode.PARTNER_SUBMIT_INCOMPLETE);
		}
		companyRepository.submit(company.id(), now());
		// 첫 제출과 반려 후 재제출 모두 이력에 남긴다. 이전 반려 사유는 이력에 그대로 있다.
		eventRepository.insert(company.id(), PartnerReviewEvent.Type.SUBMITTED, userId, null, now());
		return view(companyRepository.findById(company.id()).orElseThrow());
	}

	/** 신청자가 입력하는 사업자 정보. 역할·승인 상태는 없다. */
	public record BusinessInfo(String name, String businessNumber, String representativeName, String phone,
		String businessAddress, String introduction) {
	}

	PartnerApplicationView view(MovingCompany company) {
		return PartnerApplicationView.of(company, documentRepository.findActive(company.id()),
			eventRepository.findByCompany(company.id()));
	}

	static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}
}
