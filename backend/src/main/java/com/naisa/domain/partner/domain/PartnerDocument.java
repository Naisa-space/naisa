package com.naisa.domain.partner.domain;

import java.time.LocalDateTime;

/** 업체 증빙 파일의 정보. 파일 내용은 비공개 저장소에 있고 위치(objectKey)는 응답에 내보내지 않는다. */
public record PartnerDocument(
	Long id,
	Long companyId,
	PartnerDocumentType documentType,
	String originalName,
	String mimeType,
	long sizeBytes,
	String storageType,
	String objectKey,
	LocalDateTime createdAt) {
}
