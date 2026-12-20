package com.naisa.domain.admin.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.domain.AdminAuditLog;
import com.naisa.domain.admin.repository.AdminAuditLogRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;

import lombok.RequiredArgsConstructor;

/**
 * 관리자 작업 감사 로그. 상태를 바꾼 트랜잭션 안에서 기록해, 변경이 되돌려지면 로그도 남지 않는다.
 * 실제로 바뀐 경우에만 호출한다(같은 결정 반복·같은 상태 요청은 기록하지 않음).
 */
@Service
@RequiredArgsConstructor
public class AdminAuditService {

	private static final int HISTORY_SIZE = 100;

	private final AdminAuditLogRepository repository;
	private final UserService userService;

	@Transactional(propagation = Propagation.MANDATORY)
	public void record(Long adminId, AdminAuditLog.Action action, String targetType, Long targetId, Long targetUserId,
		String beforeState, String afterState, UserRole beforeRole, UserRole afterRole, String reason) {
		repository.insert(new AdminAuditLog(null, adminId, action, targetType, targetId, targetUserId, beforeState,
			afterState, beforeRole == null ? null : beforeRole.name(), afterRole == null ? null : afterRole.name(),
			reason, LocalDateTime.now(ZoneOffset.UTC)));
	}

	@Transactional(readOnly = true)
	public AuditPage list(Long adminId, String targetType, Long targetId, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		List<AdminAuditLog> content = repository.find(targetType, targetId, size, (long) page * size);
		long total = repository.count(targetType, targetId);
		return new AuditPage(content, page, size, total, (int) ((total + size - 1) / size));
	}

	/** 대상 하나의 처리 이력(최근 순). 관리자 확인은 부르는 쪽 유스케이스가 한다. */
	@Transactional(readOnly = true)
	public List<AdminAuditLog> history(String targetType, Long targetId) {
		return repository.find(targetType, targetId, HISTORY_SIZE, 0);
	}

	public record AuditPage(List<AdminAuditLog> content, int page, int size, long totalElements, int totalPages) {
	}
}
