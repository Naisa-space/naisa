package com.naisa.domain.floorplan.controller;

import java.io.IOException;
import java.io.InputStream;
import java.util.HexFormat;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.floorplan.domain.PlanImageFile;
import com.naisa.domain.floorplan.domain.StoredPlanImage;
import com.naisa.domain.floorplan.service.FloorPlanImageService;
import com.naisa.domain.floorplan.service.FloorPlanImageService.PlanImageContent;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 공동 편집 워크스페이스의 평면도 이미지. 본문은 이미지 파일 그대로다(멀티파트가 아니다). */
@RestController
@RequestMapping("/api/projects/{projectId}/floor-plan-images")
@RequiredArgsConstructor
@Validated
public class FloorPlanImageController {

	/**
	 * 브라우저에 두되 쓸 때마다 서버에 확인한다. 오래 두면 같은 브라우저에서 계정을 바꿔도 참여자 확인 없이 재사용된다.
	 * 내용이 같으면 ETag로 304만 돌려주므로 다시 받지는 않는다. 참여자만 받으므로 공용 캐시에는 두지 않는다.
	 */
	private static final CacheControl CACHE = CacheControl.noCache().cachePrivate();

	private final FloorPlanImageService imageService;

	@PutMapping("/{imageId}")
	public ApiResponse<PlanImageResponse> upload(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable String imageId, HttpServletRequest request)
		throws IOException {
		if (request.getContentLengthLong() > PlanImageFile.MAX_BYTES) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_TOO_LARGE);
		}
		byte[] content = readAtMost(request.getInputStream(), PlanImageFile.MAX_BYTES);
		return ApiResponse.ok(PlanImageResponse.from(
			imageService.upload(projectId, principal.userId(), imageId, content)));
	}

	@GetMapping("/{imageId}")
	public ResponseEntity<byte[]> download(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable String imageId,
		@RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
		PlanImageContent found = imageService.download(projectId, principal.userId(), imageId);
		String etag = "\"" + HexFormat.of().formatHex(found.image().fileHash()) + "\"";
		if (etag.equals(ifNoneMatch)) {
			return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(CACHE).build();
		}
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(found.image().mimeType()))
			.cacheControl(CACHE)
			.eTag(etag)
			.body(found.content());
	}

	/** 상한보다 길면 끝까지 읽지 않고 멈춘다. */
	private static byte[] readAtMost(InputStream input, int limit) throws IOException {
		byte[] content = input.readNBytes(limit + 1);
		if (content.length > limit) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_TOO_LARGE);
		}
		return content;
	}

	public record PlanImageResponse(String imageId, String mimeType, Long sizeBytes, Integer width, Integer height) {

		static PlanImageResponse from(StoredPlanImage image) {
			return new PlanImageResponse(image.imageId(), image.mimeType(), image.sizeBytes(), image.width(),
				image.height());
		}
	}
}
