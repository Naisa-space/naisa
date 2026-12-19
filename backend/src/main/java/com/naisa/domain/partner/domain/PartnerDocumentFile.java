package com.naisa.domain.partner.domain;

import java.util.Arrays;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 증빙 파일의 형식. 확장자나 Content-Type이 아니라 파일 앞부분(매직 넘버)으로 판단한다. */
public record PartnerDocumentFile(String mimeType, String extension) {

	public static final int MAX_BYTES = 10 * 1024 * 1024;
	public static final int MAX_DOCUMENTS = 5;

	private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
	private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

	public static PartnerDocumentFile inspect(byte[] content) {
		if (content.length > MAX_BYTES) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_TOO_LARGE);
		}
		if (content.length == 0) {
			throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_INVALID, "빈 파일은 올릴 수 없습니다.");
		}
		if (startsWith(content, PDF)) return new PartnerDocumentFile("application/pdf", "pdf");
		if (startsWith(content, PNG)) return new PartnerDocumentFile("image/png", "png");
		if (startsWith(content, JPEG)) return new PartnerDocumentFile("image/jpeg", "jpg");
		throw new BusinessException(ErrorCode.PARTNER_DOCUMENT_INVALID);
	}

	/** 경로·제어 문자를 지우고 255자로 자른다. 비면 형식에 맞는 기본 이름을 쓴다. */
	public String safeName(String original) {
		String name = original == null ? "" : original;
		name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
		name = name.replaceAll("[\\p{Cntrl}\"]", "").trim();
		if (name.isEmpty()) name = "증빙파일." + extension;
		return name.length() > 255 ? name.substring(0, 255) : name;
	}

	private static boolean startsWith(byte[] content, byte[] prefix) {
		return content.length >= prefix.length && Arrays.equals(content, 0, prefix.length, prefix, 0, prefix.length);
	}
}
