package com.naisa.domain.notification.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.naisa.domain.notification.service.NotificationService;
import com.naisa.domain.notification.service.NotificationService.NotificationSlice;
import com.naisa.domain.notification.service.NotificationService.UnreadCount;
import com.naisa.domain.notification.service.NotificationStreamService;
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
	private final NotificationStreamService streamService;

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

	/** 새 알림의 실시간 전송. 연결되면 ready, 이후 알림마다 notification 이벤트를 보낸다. */
	@GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal NaisaOAuth2User principal) {
		// nginx가 이벤트를 모았다가 보내지 않게 한다.
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering", "no")
			.body(streamService.connect(principal.userId()));
	}

	public record ReadAllRequest(@NotNull @Positive Long upToId) {
	}
}
