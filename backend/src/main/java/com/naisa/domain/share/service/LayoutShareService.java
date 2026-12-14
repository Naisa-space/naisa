package com.naisa.domain.share.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.share.domain.LayoutShare;
import com.naisa.domain.share.repository.LayoutShareRepository;
import com.naisa.domain.share.repository.LayoutShareRepository.NewShare;
import com.naisa.domain.workspace.domain.LayoutVersion;
import com.naisa.domain.workspace.service.LayoutVersionSnapshotService;
import com.naisa.domain.workspace.service.LayoutVersionSnapshotService.SharedSnapshot;
import tools.jackson.databind.JsonNode;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

@Service
public class LayoutShareService {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Base64.Encoder TOKEN_ENCODER = Base64.getUrlEncoder().withoutPadding();

	private final ProjectService projectService;
	private final LayoutVersionSnapshotService snapshotService;
	private final LayoutShareRepository shareRepository;
	private final Clock clock;
	private final Duration defaultTtl;
	private final Duration maxTtl;
	private final String frontendBaseUrl;

	public LayoutShareService(ProjectService projectService, LayoutVersionSnapshotService snapshotService,
		LayoutShareRepository shareRepository, Clock clock,
		@Value("${naisa.share.default-ttl:168h}") Duration defaultTtl,
		@Value("${naisa.share.max-ttl:720h}") Duration maxTtl,
		@Value("${naisa.frontend-base-url}") String frontendBaseUrl) {
		this.projectService = projectService;
		this.snapshotService = snapshotService;
		this.shareRepository = shareRepository;
		this.clock = clock;
		this.defaultTtl = defaultTtl;
		this.maxTtl = maxTtl;
		this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
	}

	@Transactional
	public IssuedShare issue(Long projectId, Long versionId, Long userId, Duration requestedTtl) {
		requireLockedOwner(projectId, userId);
		return issueLocked(projectId, versionId, userId, requestedTtl);
	}

	private IssuedShare issueLocked(Long projectId, Long versionId, Long userId, Duration requestedTtl) {
		snapshotService.requireSavedVersion(projectId, versionId);
		LocalDateTime now = now();
		if (shareRepository.findActive(projectId, now).isPresent()) {
			throw new BusinessException(ErrorCode.SHARE_ALREADY_ACTIVE);
		}
		Duration ttl = requestedTtl == null ? defaultTtl : requestedTtl;
		if (ttl.isZero() || ttl.isNegative() || ttl.compareTo(maxTtl) > 0) {
			throw new BusinessException(ErrorCode.SHARE_INVALID_EXPIRY);
		}
		String token = newToken();
		NewShare row = new NewShare(projectId, versionId, userId, hash(token), now.plus(ttl), now);
		shareRepository.insert(row);
		return new IssuedShare(row.id, projectId, versionId, "ACTIVE", row.expiresAt, row.createdAt,
			token, frontendBaseUrl + "/shared/layouts/" + token);
	}

	@Transactional(readOnly = true)
	public ShareStatus getLatest(Long projectId, Long userId) {
		requireOwner(projectId, userId);
		return shareRepository.findLatest(projectId).map(this::statusOf).orElse(null);
	}

	/** 공개 경계에서 토큰 형식·존재·폐기·만료를 모두 확인한다. */
	@Transactional(readOnly = true)
	public LayoutShare requireValid(String token) {
		if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
			throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
		}
		LayoutShare share = shareRepository.findByTokenHash(hash(token))
			.orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
		if (!projectService.isActiveProject(share.projectId())) {
			throw new BusinessException(ErrorCode.SHARE_NOT_FOUND);
		}
		if (share.revoked()) {
			throw new BusinessException(ErrorCode.SHARE_REVOKED);
		}
		if (share.expiredAt(now())) {
			throw new BusinessException(ErrorCode.SHARE_EXPIRED);
		}
		return share;
	}

	@Transactional(readOnly = true)
	public PublicLayout getPublicLayout(String token) {
		LayoutShare share = requireValid(token);
		SharedSnapshot snapshot = snapshotService.getSharedSnapshot(share.projectId(), share.versionId());
		return new PublicLayout(snapshot.version(), share.expiresAt(), snapshot.pages());
	}

	@Transactional
	public void revoke(Long projectId, Long shareId, Long userId) {
		requireLockedOwner(projectId, userId);
		LayoutShare share = shareRepository.find(projectId, shareId)
			.orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
		if (share.revoked()) {
			throw new BusinessException(ErrorCode.SHARE_REVOKED);
		}
		shareRepository.revokeAll(projectId, now());
	}

	/** 구 링크 폐기와 새 링크 저장을 같은 트랜잭션에서 끝낸다. */
	@Transactional
	public IssuedShare reissue(Long projectId, Long shareId, Long userId, Duration requestedTtl) {
		requireLockedOwner(projectId, userId);
		LayoutShare previous = shareRepository.find(projectId, shareId)
			.orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
		shareRepository.revokeAll(projectId, now());
		return issueLocked(projectId, previous.versionId(), userId, requestedTtl);
	}

	/** ProjectDeletionService가 프로젝트 행을 잠근 뒤 호출한다. 복구되더라도 기존 링크는 다시 살아나지 않는다. */
	@Transactional
	public void revokeAllForProject(Long projectId) {
		shareRepository.revokeAll(projectId, now());
	}

	private ProjectDetails requireLockedOwner(Long projectId, Long userId) {
		ProjectDetails project = projectService.lockOwnedActiveProject(projectId, userId);
		if (project.role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "공유 링크는 워크스페이스 소유자만 관리할 수 있습니다.");
		}
		return project;
	}

	private ProjectDetails requireOwner(Long projectId, Long userId) {
		ProjectDetails project = projectService.getProject(projectId, userId);
		if (project.role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "공유 링크는 워크스페이스 소유자만 관리할 수 있습니다.");
		}
		return project;
	}

	private ShareStatus statusOf(LayoutShare share) {
		String state = share.revoked() ? "REVOKED" : share.expiredAt(now()) ? "EXPIRED" : "ACTIVE";
		return new ShareStatus(share.id(), share.projectId(), share.versionId(), state,
			share.expiresAt(), share.createdAt());
	}

	private LocalDateTime now() {
		return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
	}

	private static String newToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return TOKEN_ENCODER.encodeToString(bytes);
	}

	static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
				.digest(token.getBytes(StandardCharsets.US_ASCII));
			return java.util.HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	public record ShareStatus(Long id, Long projectId, Long versionId, String state,
		LocalDateTime expiresAt, LocalDateTime createdAt) {
	}

	public record IssuedShare(Long id, Long projectId, Long versionId, String state,
		LocalDateTime expiresAt, LocalDateTime createdAt, String token, String url) {
	}

	public record PublicLayout(LayoutVersion version, LocalDateTime expiresAt, JsonNode pages) {
	}
}
