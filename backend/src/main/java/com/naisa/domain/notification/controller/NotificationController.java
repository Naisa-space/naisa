package com.naisa.domain.notification.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.notification.service.NotificationService;
import com.naisa.domain.notification.service.NotificationService.NotificationSlice;
import com.naisa.domain.notification.service.NotificationService.UnreadCount;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 본인 서비스 알림. 수신자는 항상 로그인한 회원이며 요청에서 받지 않는다. */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Validated
public class NotificationController {

	private final NotificationService notificationService;

	/** 최근 알림부터. 이어서 볼 때는 앞 응답의 nextBefore를 before로 보낸다. */
	@GetMapping
	public ApiResponse<NotificationSlice> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(defaultValue = "false") boolean unreadOnly, @RequestParam(required = false) @Positive Long before,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(notificationService.list(principal.userId(), unreadOnly, before, size));
	}

	@GetMapping("/unread-count")
	public ApiResponse<UnreadCount> unreadCount(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(notificationService.unreadCount(principal.userId()));
	}

	/** 읽음. 이미 읽었어도 200이며, 남의 알림은 없는 것으로 답한다. */
	@PostMapping("/{notificationId}/read")
	public ApiResponse<UnreadCount> read(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long notificationId) {
		return ApiResponse.ok(notificationService.read(principal.userId(), notificationId));
	}

	/** 화면에서 본 마지막 알림까지 모두 읽음. 그 뒤에 온 알림은 읽지 않은 채로 둔다. */
	@PostMapping("/read-all")
	public ApiResponse<UnreadCount> readAll(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody ReadAllRequest request) {
		return ApiResponse.ok(notificationService.readUpTo(principal.userId(), request.upToId()));
	}

	public record ReadAllRequest(@NotNull @Positive Long upToId) {
	}
}
