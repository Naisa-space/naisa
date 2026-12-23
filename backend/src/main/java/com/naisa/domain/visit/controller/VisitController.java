package com.naisa.domain.visit.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.visit.service.VisitService;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;

/** 화면이 하루 한 번 보내는 방문 알림. 로그인하지 않아도 보낼 수 있고 응답 본문은 없다. */
@RestController
@RequiredArgsConstructor
public class VisitController {

	private final VisitService visitService;

	@PostMapping("/api/visits")
	public ResponseEntity<Void> record(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody VisitRequest request) {
		visitService.record(request.visitorId(), principal == null ? null : principal.userId());
		return ResponseEntity.noContent().build();
	}

	/** 브라우저가 만든 UUID */
	record VisitRequest(@NotNull @Pattern(regexp = "^[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$") String visitorId) {
	}
}
