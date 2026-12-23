package com.naisa.domain.user.service;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.LocalCredentialPolicy;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 아이디·비밀번호 가입과 로그인(#169).
 * 가입하면 아이디를 표시 이름으로 가입을 마치고(마이페이지에서 바꿀 수 있다) 바로 토큰을 발급한다.
 * 로그인은 가입 계정을 먼저 찾고, 시연 모드가 켜져 있으면 시연 계정도 받는다.
 */
@Service
public class LocalAccountService {

	private final AppUserRepository users;
	private final PasswordEncoder encoder;
	private final TokenService tokens;
	private final ObjectProvider<DemoLoginService> demoLogin;
	private final String dummyHash;

	public LocalAccountService(AppUserRepository users, PasswordEncoder encoder, TokenService tokens,
		ObjectProvider<DemoLoginService> demoLogin) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.demoLogin = demoLogin;
		// 없는 아이디도 해시 비교 시간을 같게 들여 아이디가 있는지 알 수 없게 한다.
		this.dummyHash = encoder.encode(UUID.randomUUID().toString());
	}

	@Transactional
	public TokenService.TokenPair signup(String loginId, String password) {
		if (!LocalCredentialPolicy.isValidLoginId(loginId)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "아이디 형식이 맞지 않습니다.");
		}
		List<String> violations = LocalCredentialPolicy.passwordViolations(password);
		if (!violations.isEmpty()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "비밀번호 조건을 확인해 주세요: " + String.join(", ", violations));
		}
		if (users.findByLoginId(loginId).isPresent() || users.findByDemoLoginId(loginId).isPresent()) {
			throw new BusinessException(ErrorCode.LOGIN_ID_TAKEN);
		}
		AppUser user = users.save(new AppUser(loginId, null));
		user.completeSignup(loginId);
		users.completeSignup(user);
		try {
			users.setLocalCredentials(user.getId(), loginId, encoder.encode(password));
		} catch (DuplicateKeyException e) {
			// 같은 아이디로 동시에 가입하면 DB 유일 제약이 막는다. 트랜잭션이 되돌아가 만든 회원도 남지 않는다.
			throw new BusinessException(ErrorCode.LOGIN_ID_TAKEN);
		}
		return tokens.issue(user.getId());
	}

	@Transactional
	public TokenService.TokenPair login(String loginId, String password) {
		AppUser user = users.findByLoginId(loginId).orElse(null);
		if (user == null) {
			DemoLoginService demo = demoLogin.getIfAvailable();
			if (demo != null && users.findByDemoLoginId(loginId).isPresent()) return demo.login(loginId, password);
		}
		boolean matches = encoder.matches(password, user == null ? dummyHash : user.getPasswordHash());
		if (!matches || user == null) throw new BusinessException(ErrorCode.UNAUTHORIZED, "아이디 또는 비밀번호가 맞지 않습니다.");
		return tokens.issue(user.getId());
	}

}
