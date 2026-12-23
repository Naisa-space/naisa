package com.naisa.domain.inquiry.domain;

import java.time.LocalDateTime;

/**
 * 관리자가 보는 문의 한 건. 시각은 UTC다. {@code userName}은 보낸 회원의 지금 표시 이름이며 비회원이면 비어 있다.
 * 도배 방지용 해시는 담지 않는다.
 */
public record Inquiry(Long id, Long userId, String userName, InquiryCategory category, String title, String content,
	String email, InquiryStatus status, String adminMemo, LocalDateTime handledAt, LocalDateTime createdAt,
	Long workspaceId, boolean workspaceAvailable, int photoCount) {

	public static final int TITLE_MAX = 100;
	public static final int CONTENT_MAX = 2000;
	public static final int EMAIL_MAX = 254;
	public static final int MEMO_MAX = 500;
}
