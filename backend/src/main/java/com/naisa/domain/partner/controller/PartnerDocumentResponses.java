package com.naisa.domain.partner.controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.naisa.domain.partner.domain.PartnerDocumentFile;
import com.naisa.domain.partner.service.PartnerDocumentService.DocumentContent;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 증빙 파일 응답. 브라우저가 내용을 추측해 실행하지 않도록 첨부로 내려주고 캐시하지 않는다. */
final class PartnerDocumentResponses {

	private PartnerDocumentResponses() {
	}

	static ResponseEntity<byte[]> download(DocumentContent found) {
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(found.document().mimeType()))
			.cacheControl(CacheControl.noStore())
			.header("X-Content-Type-Options", "nosniff")
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
				.filename(found.document().originalName(), StandardCharsets.UTF_8).build().toString())
			.body(found.content());
	}

	/** 상한보다 길면 끝까지 읽지 않고 멈춘다. */
	static byte[] readAtMost(InputStream input, long declaredLength) throws IOException {
		if (declaredLength > PartnerDocumentFile.MAX_BYTES) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_TOO_LARGE);
		}
		byte[] content = input.readNBytes(PartnerDocumentFile.MAX_BYTES + 1);
		if (content.length > PartnerDocumentFile.MAX_BYTES) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_TOO_LARGE);
		}
		return content;
	}
}
