package com.naisa.domain.partner.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerDocument;
import com.naisa.domain.partner.domain.PartnerDocumentType;
import com.naisa.domain.partner.domain.PartnerReviewEvent;
import com.naisa.domain.partner.domain.PartnerServiceStatus;

/**
 * 신청자 본인과 관리자가 보는 가입 신청. 파일 저장 위치나 다른 업체 정보는 담지 않는다.
 * {@code missing}은 제출에 아직 필요한 항목이고 비어 있으면 제출할 수 있다.
 */
public record PartnerApplicationView(
	Long id,
	Long managerId,
	String name,
	String businessNumber,
	String representativeName,
	String phone,
	String businessAddress,
	String introduction,
	PartnerApprovalStatus approvalStatus,
	PartnerServiceStatus serviceStatus,
	String rejectionReason,
	boolean editable,
	boolean resubmittable,
	List<String> missing,
	List<DocumentView> documents,
	List<ReviewEventView> reviewHistory,
	LocalDateTime submittedAt,
	LocalDateTime reviewedAt,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {

	public static final String MISSING_BUSINESS_INFO = "BUSINESS_INFO";
	public static final String MISSING_BUSINESS_REGISTRATION = "BUSINESS_REGISTRATION";

	public record DocumentView(Long id, PartnerDocumentType type, String originalName, String mimeType,
		long sizeBytes, LocalDateTime createdAt) {

		static DocumentView from(PartnerDocument document) {
			return new DocumentView(document.id(), document.documentType(), document.originalName(),
				document.mimeType(), document.sizeBytes(), document.createdAt());
		}
	}

	/** 신청자에게 보이는 검토 이력. 처리한 관리자는 드러내지 않는다. */
	public record ReviewEventView(PartnerReviewEvent.Type type, String reason, LocalDateTime createdAt) {

		static ReviewEventView from(PartnerReviewEvent event) {
			return new ReviewEventView(event.eventType(), event.reason(), event.createdAt());
		}
	}

	static PartnerApplicationView of(MovingCompany company, List<PartnerDocument> documents,
		List<PartnerReviewEvent> history) {
		List<String> missing = new ArrayList<>();
		if (!company.businessInfoComplete()) missing.add(MISSING_BUSINESS_INFO);
		if (documents.stream().noneMatch(d -> d.documentType() == PartnerDocumentType.BUSINESS_REGISTRATION)) {
			missing.add(MISSING_BUSINESS_REGISTRATION);
		}
		boolean editable = company.approvalStatus().editableByApplicant();
		return new PartnerApplicationView(company.id(), company.managerId(), company.name(), company.businessNumber(),
			company.representativeName(), company.phone(), company.businessAddress(), company.introduction(),
			company.approvalStatus(), company.serviceStatus(), company.rejectionReason(), editable,
			company.approvalStatus() == PartnerApprovalStatus.REJECTED, List.copyOf(missing),
			documents.stream().map(DocumentView::from).toList(),
			history.stream().map(ReviewEventView::from).toList(), company.submittedAt(), company.reviewedAt(),
			company.createdAt(), company.updatedAt());
	}
}
