package com.naisa.domain.inquiry.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.inquiry.domain.InquiryStatus;
import com.naisa.domain.inquiry.repository.InquiryRepository;
import com.naisa.domain.inquiry.repository.InquiryRepository.NewInquiry;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 문의·피드백 접수와 관리자 처리.
 * 로그인하지 않아도 보낼 수 있으므로, 같은 사람(회원이면 회원 번호, 아니면 IP)은 1시간에 {@link #HOURLY_LIMIT}건까지만 받는다.
 * 회원 번호와 IP는 원래 값 대신 SHA-256만 저장한다.
 */
@Service
public class InquiryService {

	public static final int HOURLY_LIMIT = 5;

	private final InquiryRepository repository;
	private final UserService userService;
	private final Clock clock;

	@Autowired
	public InquiryService(InquiryRepository repository, UserService userService) {
		this(repository, userService, Clock.systemUTC());
	}

	InquiryService(InquiryRepository repository, UserService userService, Clock clock) {
		this.repository = repository;
		this.userService = userService;
		this.clock = clock;
	}

	@Transactional
	public InquiryReceipt submit(Long userId, String clientIp, InquiryCategory category, String title, String content,
		String email) {
		String clientHash = sha256(userId != null ? "user:" + userId : "ip:" + clientIp);
		LocalDateTime now = now();
		if (repository.countSince(clientHash, now.minusHours(1)) >= HOURLY_LIMIT) {
			throw new BusinessException(ErrorCode.INQUIRY_RATE_LIMIT);
		}
		NewInquiry row = new NewInquiry();
		row.userId = userId;
		row.category = category;
		row.title = title.strip();
		row.content = content.strip();
		row.email = email == null || email.isBlank() ? null : email.strip();
		row.clientHash = clientHash;
		row.now = now;
		if (row.title.isEmpty() || row.content.isEmpty()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "제목과 내용을 입력해 주세요.");
		}
		repository.insert(row);
		return new InquiryReceipt(row.id, now);
	}

	@Transactional(readOnly = true)
	public AdminPage<Inquiry> list(Long adminId, InquiryStatus status, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return AdminPage.of(repository.findAll(status, size, (long) page * size), page, size, repository.count(status));
	}

	@Transactional(readOnly = true)
	public Inquiry get(Long adminId, Long inquiryId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return find(inquiryId);
	}

	/** 처리 완료나 다시 접수로 바꾸고 관리자 메모를 남긴다. */
	@Transactional
	public Inquiry changeStatus(Long adminId, Long inquiryId, InquiryStatus status, String memo) {
		userService.requireRole(adminId, UserRole.ADMIN);
		find(inquiryId);
		String cleanMemo = memo == null || memo.isBlank() ? null : memo.strip();
		boolean resolved = status == InquiryStatus.RESOLVED;
		repository.updateStatus(inquiryId, status, cleanMemo, resolved ? adminId : null, resolved ? now() : null);
		return find(inquiryId);
	}

	private Inquiry find(Long inquiryId) {
		return repository.findById(inquiryId).orElseThrow(() -> new BusinessException(ErrorCode.INQUIRY_NOT_FOUND));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock.withZone(ZoneOffset.UTC)).truncatedTo(ChronoUnit.MILLIS);
	}

	private static String sha256(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
