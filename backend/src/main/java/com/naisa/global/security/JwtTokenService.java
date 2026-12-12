package com.naisa.global.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

@Component
public class JwtTokenService {

	private static final String ISSUER = "naisa";
	private final JwtProperties properties;
	private final byte[] secret;
	private final Clock clock;

	@Autowired
	public JwtTokenService(JwtProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
		String configured = properties.jwtSecret();
		if (configured == null || configured.isBlank()) {
			if (!properties.allowEphemeralSecret()) {
				throw new IllegalStateException("JWT_SECRET must be configured outside local and test environments.");
			}
			this.secret = new byte[32];
			new SecureRandom().nextBytes(this.secret);
		}
		else {
			this.secret = configured.getBytes(StandardCharsets.UTF_8);
			if (this.secret.length < 32) {
				throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes.");
			}
		}
	}

	JwtTokenService(JwtProperties properties) {
		this(properties, Clock.systemUTC());
	}

	public IssuedToken issueAccessToken(Long userId) {
		return issue(userId, TokenType.ACCESS, JwtProperties.ACCESS_TOKEN_TTL);
	}

	public IssuedToken issueRefreshToken(Long userId) {
		return issue(userId, TokenType.REFRESH, properties.refreshTokenTtl());
	}

	public VerifiedToken verifyAccessToken(String token) {
		return verify(token, TokenType.ACCESS);
	}

	public VerifiedToken verifyRefreshToken(String token) {
		return verify(token, TokenType.REFRESH);
	}

	private IssuedToken issue(Long userId, TokenType type, java.time.Duration ttl) {
		Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant expiresAt = issuedAt.plus(ttl);
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
			.issuer(ISSUER)
			.subject(userId.toString())
			.jwtID(UUID.randomUUID().toString())
			.issueTime(Date.from(issuedAt))
			.expirationTime(Date.from(expiresAt))
			.claim("token_type", type.value)
			.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		try {
			jwt.sign(new MACSigner(secret));
		}
		catch (JOSEException exception) {
			throw new IllegalStateException("JWT를 발급할 수 없습니다.", exception);
		}
		return new IssuedToken(jwt.serialize(), expiresAt);
	}

	public long remainingSeconds(VerifiedToken token) {
		return Math.max(0, java.time.Duration.between(clock.instant(), token.expiresAt()).toSeconds());
	}

	private VerifiedToken verify(String token, TokenType expectedType) {
		try {
			SignedJWT jwt = SignedJWT.parse(token);
			if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
				|| !jwt.verify(new MACVerifier(secret))) {
				throw new InvalidJwtException();
			}
			JWTClaimsSet claims = jwt.getJWTClaimsSet();
			Instant expiresAt = claims.getExpirationTime() == null ? null : claims.getExpirationTime().toInstant();
			if (!ISSUER.equals(claims.getIssuer()) || expiresAt == null || !expiresAt.isAfter(clock.instant())
				|| !expectedType.value.equals(claims.getStringClaim("token_type"))) {
				throw new InvalidJwtException();
			}
			return new VerifiedToken(Long.valueOf(claims.getSubject()), expiresAt);
		}
		catch (ParseException | JOSEException | IllegalArgumentException exception) {
			throw new InvalidJwtException();
		}
	}

	private enum TokenType {
		ACCESS("access"), REFRESH("refresh");
		private final String value;
		TokenType(String value) { this.value = value; }
	}

	public record IssuedToken(String value, Instant expiresAt) {}
	public record VerifiedToken(Long userId, Instant expiresAt) {}
	public static final class InvalidJwtException extends RuntimeException {}
}
