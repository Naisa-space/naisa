package com.naisa.domain.floorplanscan.controller;

import java.io.IOException;
import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.floorplanscan.service.FloorPlanScanService;
import com.naisa.domain.floorplanscan.service.FloorPlanScanService.ScanView;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/**
 * 평면도 인식. 본문은 이미지 파일 그대로다. 요청은 202와 작업을 돌려주고, 화면은 Location의 작업을 끝날 때까지 다시 묻는다.
 * 재사용한 결과면 처음부터 DONE이다. 마음에 들지 않으면 {@code fresh=true}(와 선택한 {@code hint})로 다시 요청한다.
 */
@RestController
@RequestMapping("/api/projects/{projectId}/floor-plan-scans")
@RequiredArgsConstructor
@Validated
public class FloorPlanScanController {

	private final FloorPlanScanService scanService;

	@PostMapping
	public ResponseEntity<ApiResponse<ScanView>> request(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @RequestParam(defaultValue = "false") boolean fresh,
		@RequestParam(required = false) String hint, HttpServletRequest request) throws IOException {
		if (request.getContentLengthLong() > ScanImage.MAX_BYTES) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_TOO_LARGE);
		}
		byte[] content = request.getInputStream().readNBytes(ScanImage.MAX_BYTES + 1);
		if (content.length > ScanImage.MAX_BYTES) throw new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_TOO_LARGE);
		ScanView scan = scanService.request(projectId, principal.userId(), content, fresh, hint);
		URI location = URI.create("/api/projects/%d/floor-plan-scans/%d".formatted(projectId, scan.id()));
		return ResponseEntity.accepted().location(location).body(ApiResponse.ok(scan));
	}

	@GetMapping("/{scanId}")
	public ApiResponse<ScanView> find(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long scanId) {
		return ApiResponse.ok(scanService.find(projectId, principal.userId(), scanId));
	}
}
