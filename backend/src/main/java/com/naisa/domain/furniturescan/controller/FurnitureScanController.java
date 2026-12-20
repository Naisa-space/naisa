package com.naisa.domain.furniturescan.controller;

import java.io.IOException;
import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.furniturescan.domain.ScanImage;
import com.naisa.domain.furniturescan.service.FurnitureScanService;
import com.naisa.domain.furniturescan.service.FurnitureScanService.ScanView;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/**
 * 가구 사진 분석. 본문은 사진 파일 그대로다(평면도 이미지처럼 멀티파트가 아니다). 요청은 202와 작업을 돌려주고, 화면은 Location의 작업을 끝날 때까지 다시 묻는다.
 * 재사용한 결과면 처음부터 DONE이다.
 */
@RestController
@RequestMapping("/api/projects/{projectId}/furniture-scans")
@RequiredArgsConstructor
@Validated
public class FurnitureScanController {

	private final FurnitureScanService scanService;

	@PostMapping
	public ResponseEntity<ApiResponse<ScanView>> request(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, HttpServletRequest request) throws IOException {
		// 길이를 미리 알면 읽기 전에 거절하고, 모르면 한도보다 1바이트 더 읽어 본다.
		if (request.getContentLengthLong() > ScanImage.MAX_BYTES) {
			throw new BusinessException(ErrorCode.FURNITURE_SCAN_TOO_LARGE);
		}
		byte[] content = request.getInputStream().readNBytes(ScanImage.MAX_BYTES + 1);
		if (content.length > ScanImage.MAX_BYTES) throw new BusinessException(ErrorCode.FURNITURE_SCAN_TOO_LARGE);
		ScanView scan = scanService.request(projectId, principal.userId(), content);
		URI location = URI.create("/api/projects/%d/furniture-scans/%d".formatted(projectId, scan.id()));
		return ResponseEntity.accepted().location(location).body(ApiResponse.ok(scan));
	}

	@GetMapping("/{scanId}")
	public ApiResponse<ScanView> find(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long scanId) {
		return ApiResponse.ok(scanService.find(projectId, principal.userId(), scanId));
	}
}
