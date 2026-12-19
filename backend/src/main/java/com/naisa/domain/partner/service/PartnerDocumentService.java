package com.naisa.domain.partner.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerDocument;
import com.naisa.domain.partner.domain.PartnerDocumentFile;
import com.naisa.domain.partner.domain.PartnerDocumentType;
import com.naisa.domain.partner.repository.MovingCompanyRepository;
import com.naisa.domain.partner.repository.PartnerDocumentRepository;
import com.naisa.domain.partner.repository.PartnerDocumentRepository.NewDocument;
import com.naisa.domain.partner.repository.PartnerDocumentRepository.NewFile;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.storage.FileStorage;

import lombok.RequiredArgsConstructor;

/**
 * 업체 증빙 파일. 내용은 비공개 저장소에 두고 신청자 본인 또는 관리자에게만 내려준다.
 * 파일 이름·사업자 정보는 로그에 남기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class PartnerDocumentService {

	private final MovingCompanyRepository companyRepository;
	private final PartnerDocumentRepository documentRepository;
	private final PartnerApplicationService applicationService;
	private final FileStorage storage;
	private final TransactionTemplate transaction;

	/**
	 * 파일을 먼저 저장하고, 신청을 잠근 뒤 연결한다. 어느 단계든 실패하면 저장한 파일만 지우고
	 * 기존 신청과 증빙 연결은 그대로 둔다.
	 */
	public PartnerApplicationView upload(Long userId, PartnerDocumentType type, String fileName, byte[] content) {
		PartnerDocumentFile file = PartnerDocumentFile.inspect(content);
		MovingCompany company = requireEditable(companyRepository.findByManager(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_APPLICATION_NOT_FOUND)));
		String key = "partner-documents/%d/%s.%s".formatted(company.id(), UUID.randomUUID(), file.extension());
		storage.write(key, content);
		try {
			transaction.executeWithoutResult(status -> {
				MovingCompany locked = requireEditable(companyRepository.lockById(company.id()).orElseThrow());
				if (documentRepository.countActive(locked.id()) >= PartnerDocumentFile.MAX_DOCUMENTS) {
					throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_LIMIT);
				}
				NewFile row = new NewFile(storage.type(), key, file.mimeType(), content.length, sha256(content),
					PartnerApplicationService.now());
				documentRepository.insertFile(row);
				documentRepository.insertDocument(new NewDocument(locked.id(), type, row.id, file.safeName(fileName),
					userId, PartnerApplicationService.now()));
			});
		}
		catch (RuntimeException exception) {
			storage.delete(key);
			throw exception;
		}
		return applicationService.view(companyRepository.findById(company.id()).orElseThrow());
	}

	/** 신청자 본인의 증빙. 다른 업체의 문서 ID는 없는 것으로 본다. */
	@Transactional(readOnly = true)
	public DocumentContent downloadMine(Long userId, Long documentId) {
		MovingCompany company = companyRepository.findByManager(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND));
		return read(company.id(), documentId);
	}

	/** 관리자 심사용. 관리자 권한은 경로(/api/admin/**)에서 확인한다. */
	@Transactional(readOnly = true)
	public DocumentContent downloadForReview(Long companyId, Long documentId) {
		return read(companyId, documentId);
	}

	@Transactional
	public PartnerApplicationView deleteMine(Long userId, Long documentId) {
		MovingCompany company = requireEditable(companyRepository.lockByManager(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND)));
		if (documentRepository.softDelete(company.id(), documentId, PartnerApplicationService.now()) != 1) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND);
		}
		return applicationService.view(company);
	}

	private DocumentContent read(Long companyId, Long documentId) {
		PartnerDocument document = documentRepository.find(companyId, documentId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND));
		if (!document.storageType().equals(storage.type())) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND);
		}
		byte[] content = storage.read(document.objectKey())
			.orElseThrow(() -> new BusinessException(ErrorCode.PARTNER_DOCUMENT_NOT_FOUND));
		return new DocumentContent(document, content);
	}

	private static MovingCompany requireEditable(MovingCompany company) {
		if (!company.approvalStatus().editableByApplicant()) {
			throw new BusinessException(ErrorCode.PARTNER_APPLICATION_LOCKED);
		}
		return company;
	}

	private static byte[] sha256(byte[] content) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(content);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	public record DocumentContent(PartnerDocument document, byte[] content) {
	}
}
