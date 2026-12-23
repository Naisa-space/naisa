package com.naisa.domain.inquiry.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.inquiry.service.InquiryReceipt;
import com.naisa.domain.inquiry.service.InquiryService;
import com.naisa.domain.inquiry.repository.InquiryPhotoRepository.Photo;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import lombok.RequiredArgsConstructor;

/** 문의·피드백 접수. 로그인하지 않아도 보낼 수 있고, 로그인했으면 회원 번호를 함께 남긴다. */
@RestController
@RequiredArgsConstructor
@Validated
public class InquiryController {

	private final InquiryService inquiryService;

	@PostMapping(value = "/api/inquiries", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<InquiryReceipt> submit(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody InquiryRequest request, HttpServletRequest http) {
		return ApiResponse.ok(inquiryService.submit(principal == null ? null : principal.userId(), http.getRemoteAddr(),
			request.category(), request.title(), request.content(), request.email(), request.workspaceId(), List.of()));
	}

	@PostMapping(value = "/api/inquiries", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<InquiryReceipt> submitPhotos(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestPart("request") InquiryRequest request,
		@RequestPart(value = "photos", required = false) List<MultipartFile> photos, HttpServletRequest http)
		throws IOException {
		List<byte[]> content = new ArrayList<>();
		if (photos != null) {
			if (photos.size() > 3) throw new BusinessException(ErrorCode.INQUIRY_PHOTO_INVALID);
			for (MultipartFile photo : photos) {
				try (var input = photo.getInputStream()) {
					byte[] bytes = input.readNBytes(ScanImage.MAX_BYTES + 1);
					if (bytes.length > ScanImage.MAX_BYTES) throw new BusinessException(ErrorCode.INQUIRY_PHOTO_TOO_LARGE);
					content.add(bytes);
				}
			}
		}
		return ApiResponse.ok(inquiryService.submit(principal == null ? null : principal.userId(), http.getRemoteAddr(),
			request.category(), request.title(), request.content(), request.email(), request.workspaceId(), content));
	}

	@GetMapping("/api/inquiries/{inquiryId}/photos")
	public ApiResponse<List<Photo>> photos(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long inquiryId) {
		return ApiResponse.ok(inquiryService.photos(principal.userId(), inquiryId));
	}

	@GetMapping("/api/inquiries/{inquiryId}/photos/{photoId}")
	public ResponseEntity<byte[]> photo(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long inquiryId, @PathVariable @Positive Long photoId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG)
			.header("X-Content-Type-Options", "nosniff")
			.body(inquiryService.photo(principal.userId(), inquiryId, photoId));
	}

	/** 이메일은 답변을 받고 싶을 때만 적는다. */
	public record InquiryRequest(@NotNull InquiryCategory category,
		@NotBlank @Size(max = Inquiry.TITLE_MAX) String title,
		@NotBlank @Size(max = Inquiry.CONTENT_MAX) String content,
		@Email @Size(max = Inquiry.EMAIL_MAX) String email, @Positive Long workspaceId) {
	}
}
