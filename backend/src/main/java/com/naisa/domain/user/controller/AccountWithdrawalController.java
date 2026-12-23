package com.naisa.domain.user.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.naisa.domain.user.service.AccountWithdrawalService;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.security.NaisaOAuth2User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class AccountWithdrawalController {
	private final AccountWithdrawalService withdrawals;
	private final AuthCookieService cookies;

	@PostMapping("/api/users/me/withdrawal")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void withdraw(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody WithdrawalRequest body, HttpServletRequest request, HttpServletResponse response) {
		withdrawals.withdraw(principal.userId(), body.confirmation());
		if (request.getSession(false) != null) request.getSession(false).invalidate();
		SecurityContextHolder.clearContext();
		cookies.clearRefresh(response);
		cookies.clearAccessHandoff(response);
		cookies.clearSession(response);
		response.setHeader("Cache-Control", "no-store");
	}

	public record WithdrawalRequest(@NotNull @Size(max = 100) String confirmation) {
	}
}
