package com.naisa.domain.user.service;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.config.DemoMode;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@DemoMode
public class DemoLoginService {

	private final AppUserRepository users;
	private final PasswordEncoder encoder;
	private final TokenService tokens;
	private final String dummyHash;

	public DemoLoginService(AppUserRepository users, PasswordEncoder encoder, TokenService tokens) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.dummyHash = encoder.encode(java.util.UUID.randomUUID().toString());
	}

	@Transactional
	public TokenService.TokenPair login(String loginId, String password) {
		AppUser user = users.findByDemoLoginId(loginId).orElse(null);
		boolean matches = encoder.matches(password, user == null ? dummyHash : user.getPasswordHash());
		if (!matches || user == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
		return tokens.issue(user.getId());
	}
}
