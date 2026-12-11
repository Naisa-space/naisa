package com.naisa.domain.member.service;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.member.repository.InviteAttemptRepository;
import com.naisa.domain.member.repository.InviteAttemptRepository.Attempt;

import lombok.RequiredArgsConstructor;

/**
 * 초대 비밀번호 시도를 센다. 비밀번호를 확인하기 전에 먼저 세고 바로 저장하므로,
 * 같은 사람이 동시에 여러 번 보내도 제한보다 많이 확인받지 못한다.
 */
@Component
@RequiredArgsConstructor
class InviteAttempts {

	static final int MAX_FAILURES = 5;
	static final Duration LOCK_TIME = Duration.ofMinutes(15);

	private final InviteAttemptRepository repository;

	/**
	 * 이번이 몇 번째 시도인지 센다. {@link #LOCK_TIME}보다 오래된 기록은 지난 일로 보고 1부터 다시 센다.
	 * @return 잠겨 있으면 잠금이 끝나는 시각을 담는다.
	 */
	@Transactional
	public Try next(Long projectId, Long userId, LocalDateTime now) {
		try {
			repository.insert(projectId, userId, now);
		}
		catch (DuplicateKeyException ignored) {
			// 앞서 시도한 적이 있다.
		}
		Attempt attempt = repository.findForUpdate(projectId, userId);
		if (attempt.lockedUntil() != null && attempt.lockedUntil().isAfter(now)) {
			return new Try(0, attempt.lockedUntil());
		}
		boolean stale = attempt.updatedAt().isBefore(now.minus(LOCK_TIME));
		int count = stale ? 1 : attempt.failures() + 1;
		if (count > MAX_FAILURES) {
			// 앞선 시도가 아직 잠그지 못했다. 확인하지 않고 바로 잠근다.
			return new Try(count, lock(projectId, userId, now));
		}
		repository.update(projectId, userId, count, null, now);
		return new Try(count, null);
	}

	public LocalDateTime lock(Long projectId, Long userId, LocalDateTime now) {
		LocalDateTime until = now.plus(LOCK_TIME);
		repository.update(projectId, userId, 0, until, now);
		return until;
	}

	public void clear(Long projectId, Long userId) {
		repository.delete(projectId, userId);
	}

	public void clearProject(Long projectId) {
		repository.deleteByProject(projectId);
	}

	/** @param lockedUntil 잠겨 있으면 잠금이 끝나는 시각, 아니면 {@code null} */
	record Try(int count, LocalDateTime lockedUntil) {
	}
}
