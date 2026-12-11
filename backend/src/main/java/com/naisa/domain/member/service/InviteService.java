package com.naisa.domain.member.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.member.domain.InviteLink;
import com.naisa.domain.member.repository.InviteLinkRepository;
import com.naisa.domain.member.repository.MemberRepository;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.MoveProjectRepository;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 협업자 초대 링크의 관리(소유자)와 링크로 참여하기. */
@Service
@RequiredArgsConstructor
public class InviteService {

	private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder();

	private final ProjectService projectService;
	private final MoveProjectRepository projectRepository;
	private final InviteLinkRepository linkRepository;
	private final InviteAttempts attempts;
	private final MemberRepository memberRepository;

	@Transactional(readOnly = true)
	public Optional<InviteLink> getLink(Long projectId, Long userId) {
		requireOwner(projectId, userId);
		return linkRepository.find(projectId);
	}

	/**
	 * 링크가 없으면 새로 만든다. 비밀번호를 쓰는데 {@code password}가 없으면 지금 비밀번호를 그대로 둔다.
	 * 비밀번호가 바뀌면 그동안 틀린 기록과 잠금도 지운다.
	 */
	@Transactional
	public InviteLink saveLink(Long projectId, Long userId, ProjectRole role, boolean passwordRequired,
		String password) {
		requireOwner(projectId, userId);
		InviteLink.requireMemberRole(role);
		Optional<InviteLink> existing = linkRepository.find(projectId);
		String hash = passwordHash(existing, passwordRequired, password);
		LocalDateTime now = now();
		if (existing.isPresent()) {
			linkRepository.update(projectId, role, hash, now);
		}
		else {
			try {
				linkRepository.insert(projectId, InviteLink.newCode(), role, hash, userId, now);
			}
			catch (DuplicateKeyException exception) {
				// 같은 프로젝트의 링크를 동시에 만들었다. 먼저 만든 링크에 이 설정을 덮는다.
				if (linkRepository.update(projectId, role, hash, now) != 1) {
					throw exception;
				}
			}
		}
		if (!Objects.equals(hash, existing.map(InviteLink::passwordHash).orElse(null))) {
			attempts.clearProject(projectId);
		}
		return linkRepository.find(projectId).orElseThrow();
	}

	/** 코드를 바꿔 예전 링크로는 들어오지 못하게 한다. 역할과 비밀번호는 그대로다. */
	@Transactional
	public InviteLink renewCode(Long projectId, Long userId) {
		requireOwner(projectId, userId);
		if (linkRepository.updateCode(projectId, InviteLink.newCode(), now()) != 1) {
			throw new BusinessException(ErrorCode.INVITE_NOT_FOUND);
		}
		return linkRepository.find(projectId).orElseThrow();
	}

	@Transactional
	public void deleteLink(Long projectId, Long userId) {
		requireOwner(projectId, userId);
		linkRepository.delete(projectId);
		attempts.clearProject(projectId);
	}

	/** 비밀번호를 걸어 둔 워크스페이스는 참여하기 전에는 이름을 보여 주지 않는다. */
	@Transactional(readOnly = true)
	public InvitePreview preview(String code, Long userId) {
		InviteLink link = findLink(code);
		ProjectDetails project = projectRepository.findProject(link.projectId())
			.orElseThrow(() -> new BusinessException(ErrorCode.INVITE_NOT_FOUND));
		ProjectRole joinedRole = currentRole(link.projectId(), userId);
		boolean hidden = link.passwordRequired() && joinedRole == null;
		return new InvitePreview(project.id(), hidden ? null : project.name(), project.ownerDisplayName(),
			link.role(), link.passwordRequired(), joinedRole);
	}

	/**
	 * 링크의 역할로 참여한다. 이미 참여한 사람은 역할을 바꾸지 않고 지금 역할을 돌려준다.
	 * 틀린 비밀번호도 남아야 하므로 하나의 트랜잭션으로 묶지 않는다. 참여자 추가는 모든 확인이 끝난 뒤 한 번에 한다.
	 */
	public JoinResult join(String code, Long userId, String password) {
		InviteLink link = findLink(code);
		Long projectId = link.projectId();
		ProjectRole current = currentRole(projectId, userId);
		if (current != null) {
			return new JoinResult(projectId, current, false);
		}
		if (link.passwordRequired()) {
			checkPassword(link, userId, password);
		}
		try {
			memberRepository.insert(projectId, userId, link.role(), now());
		}
		catch (DuplicateKeyException exception) {
			// 같은 사람이 동시에 두 번 참여했다. 먼저 들어간 역할을 그대로 쓴다.
			return new JoinResult(projectId, Objects.requireNonNull(currentRole(projectId, userId)), false);
		}
		return new JoinResult(projectId, link.role(), true);
	}

	private void checkPassword(InviteLink link, Long userId, String password) {
		// 형식이 틀린 값은 맞을 수 없으니 세지 않고 돌려보낸다.
		InviteLink.requirePassword(password);
		Long projectId = link.projectId();
		LocalDateTime now = now();
		InviteAttempts.Try attempt = attempts.next(projectId, userId, now);
		if (attempt.lockedUntil() != null) {
			throw locked(attempt.lockedUntil(), now);
		}
		if (ENCODER.matches(password, link.passwordHash())) {
			attempts.clear(projectId, userId);
			return;
		}
		if (attempt.count() >= InviteAttempts.MAX_FAILURES) {
			throw locked(attempts.lock(projectId, userId, now), now);
		}
		throw new BusinessException(ErrorCode.INVITE_PASSWORD_MISMATCH,
			"초대 비밀번호가 맞지 않습니다. " + (InviteAttempts.MAX_FAILURES - attempt.count()) + "번 더 틀리면 "
				+ InviteAttempts.LOCK_TIME.toMinutes() + "분 동안 참여할 수 없습니다.");
	}

	private static BusinessException locked(LocalDateTime until, LocalDateTime now) {
		long minutes = Math.max(1, (Duration.between(now, until).toSeconds() + 59) / 60);
		return new BusinessException(ErrorCode.INVITE_LOCKED, "비밀번호를 " + InviteAttempts.MAX_FAILURES
			+ "번 틀려 잠시 참여할 수 없습니다. " + minutes + "분 뒤에 다시 시도해 주세요.");
	}

	private String passwordHash(Optional<InviteLink> existing, boolean passwordRequired, String password) {
		if (!passwordRequired) {
			if (password != null) {
				throw new BusinessException(ErrorCode.INVALID_INPUT, "비밀번호를 쓰지 않을 때는 비밀번호를 보내지 않습니다.");
			}
			return null;
		}
		if (password != null) {
			return ENCODER.encode(InviteLink.requirePassword(password));
		}
		return existing.map(InviteLink::passwordHash)
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT, "비밀번호 4자리를 입력해 주세요."));
	}

	private InviteLink findLink(String code) {
		if (!InviteLink.isCode(code)) {
			throw new BusinessException(ErrorCode.INVITE_NOT_FOUND);
		}
		return linkRepository.findByCode(code).orElseThrow(() -> new BusinessException(ErrorCode.INVITE_NOT_FOUND));
	}

	private ProjectRole currentRole(Long projectId, Long userId) {
		return projectRepository.findAccessibleProject(projectId, userId).map(ProjectDetails::role).orElse(null);
	}

	private void requireOwner(Long projectId, Long userId) {
		if (projectService.getProject(projectId, userId).role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "소유자만 초대 링크를 관리할 수 있습니다.");
		}
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}

	/** @param joinedRole 이미 참여했으면 지금 역할, 아니면 {@code null} */
	public record InvitePreview(Long projectId, String name, String ownerDisplayName, ProjectRole role,
		boolean passwordRequired, ProjectRole joinedRole) {
	}

	/** @param joined 이번 요청으로 새로 참여했으면 true */
	public record JoinResult(Long projectId, ProjectRole role, boolean joined) {
	}
}
