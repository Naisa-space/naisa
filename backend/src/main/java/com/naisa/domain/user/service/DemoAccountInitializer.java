package com.naisa.domain.user.service;

import java.io.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;

import com.naisa.domain.partner.service.DemoPartnerService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.config.DemoMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 파일을 먼저 보존한다. DB 트랜잭션 실패 뒤 재시작해도 같은 비밀번호로 초기화한다. */
@Component
@DemoMode
public class DemoAccountInitializer implements ApplicationRunner {
	public static final Map<String, UserRole> ACCOUNTS = Map.of(
		"demo-user", UserRole.USER, "demo-partner-a", UserRole.PARTNER,
		"demo-partner-b", UserRole.PARTNER, "demo-admin", UserRole.ADMIN);

	private final AppUserRepository users;
	private final PasswordEncoder encoder;
	private final DemoPartnerService partners;
	private final Path credentialsFile;

	public DemoAccountInitializer(AppUserRepository users, PasswordEncoder encoder, DemoPartnerService partners,
		@Value("${naisa.demo.credentials-file}") String credentialsFile) {
		this.users = users;
		this.encoder = encoder;
		this.partners = partners;
		this.credentialsFile = Path.of(credentialsFile).toAbsolutePath();
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) throws IOException {
		Properties credentials = loadOrCreate();
		for (var account : ACCOUNTS.entrySet()) {
			String login = account.getKey();
			String password = credentials.getProperty(login);
			if (password == null || password.isBlank()) {
				throw new IllegalStateException("시연 자격증명 파일에 계정이 누락되었습니다: " + login);
			}
			AppUser user = users.findByDemoLoginId(login).orElse(null);
			if (user == null) {
				user = users.save(new AppUser(login, null));
				user.completeSignup(login);
				users.completeSignup(user);
				users.setDemoCredentials(user.getId(), login, encoder.encode(password));
				users.changeRole(user.getId(), UserRole.USER, account.getValue(), java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
				users.skipMibtOnboardingIfPending(user.getId(), java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
			} else if (!encoder.matches(password, user.getPasswordHash())) {
				throw new IllegalStateException("기존 시연 계정과 자격증명 파일이 일치하지 않습니다: " + login);
			}
			if (account.getValue() == UserRole.PARTNER) partners.initialize(user.getId(), login);
		}
	}

	private Properties loadOrCreate() throws IOException {
		if (!Files.exists(credentialsFile)) {
			if (ACCOUNTS.keySet().stream().anyMatch(id -> users.findByDemoLoginId(id).isPresent())) {
				throw new IllegalStateException("기존 시연 계정의 자격증명 파일을 복원해 주세요. 비밀번호는 재설정하지 않습니다.");
			}
			Files.createDirectories(credentialsFile.getParent());
			Properties generated = new Properties();
			SecureRandom random = new SecureRandom();
			for (String id : ACCOUNTS.keySet()) {
				byte[] bytes = new byte[24];
				random.nextBytes(bytes);
				generated.setProperty(id, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
			}
			// CREATE_NEW prevents overwriting a credential file from another startup.
			try (OutputStream output = Files.newOutputStream(credentialsFile, StandardOpenOption.CREATE_NEW)) {
				generated.store(output, "Naisa demo credentials - local only, do not commit or publish");
			}
		}
		Properties result = new Properties();
		try (InputStream input = Files.newInputStream(credentialsFile)) { result.load(input); }
		return result;
	}
}
