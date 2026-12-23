package com.naisa.domain.user.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.repository.RefreshTokenRepository;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.security.JwtTokenService;
import com.naisa.global.security.JwtProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TokenService {

	private final JwtTokenService jwtTokenService;
	private final RefreshTokenRepository refreshTokenRepository;
	private final AppUserRepository users;

	@Transactional
	public TokenPair issue(Long userId) {
		lockActiveUser(userId);
		return issue(userId, UUID.randomUUID().toString());
	}

	private TokenPair issue(Long userId, String sessionId) {
		JwtTokenService.IssuedToken access = jwtTokenService.issueAccessToken(userId);
		JwtTokenService.IssuedToken refresh = jwtTokenService.issueRefreshToken(userId);
		LocalDateTime now = now();
		refreshTokenRepository.insert(userId, sessionId, hash(refresh.value()),
			LocalDateTime.ofInstant(refresh.expiresAt(), ZoneOffset.UTC), now);
		return TokenPair.of(access, refresh);
	}

	@Transactional
	public TokenPair rotate(String rawRefreshToken) {
		JwtTokenService.VerifiedToken verified;
		try {
			verified = jwtTokenService.verifyRefreshToken(rawRefreshToken);
		}
		catch (JwtTokenService.InvalidJwtException exception) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		String hash = hash(rawRefreshToken);
		LocalDateTime now = now();
		// Same lock order as withdrawal: account first, then refresh tokens.
		lockActiveUser(verified.userId());
		// 갱신과 로그아웃이 같은 조상 토큰으로 겹쳐도 자식 토큰이 폐기 뒤에 생기지 않게 직렬화한다.
		String sessionId = refreshTokenRepository.findSessionIdForUpdate(verified.userId(), hash);
		if (sessionId == null || !refreshTokenRepository.isActive(verified.userId(), hash, now)
			|| refreshTokenRepository.revokeActive(verified.userId(), hash, now) != 1) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		return issue(verified.userId(), sessionId);
	}

	@Transactional
	public void revoke(String rawRefreshToken) {
		if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
			String sessionId = refreshTokenRepository.findSessionIdByHashForUpdate(hash(rawRefreshToken));
			if (sessionId != null) refreshTokenRepository.revokeSession(sessionId, now());
		}
	}

	/** Caller holds the account lock, preventing refresh from creating a token after withdrawal. */
	@Transactional
	public void revokeAll(Long userId) {
		refreshTokenRepository.revokeAll(userId, now());
	}

	private void lockActiveUser(Long userId) {
		if (users.findByIdForUpdate(userId).filter(user -> user.getWithdrawnAt() == null).isEmpty()) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
	}

	private static String hash(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
				.digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }

	public record TokenPair(String accessToken, String refreshToken, long accessExpiresIn,
		java.time.Instant refreshExpiresAt) {
		static TokenPair of(JwtTokenService.IssuedToken access, JwtTokenService.IssuedToken refresh) {
			return new TokenPair(access.value(), refresh.value(),
				JwtProperties.ACCESS_TOKEN_TTL.toSeconds(), refresh.expiresAt());
		}
	}
}
