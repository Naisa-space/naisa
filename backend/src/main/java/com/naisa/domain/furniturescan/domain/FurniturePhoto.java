package com.naisa.domain.furniturescan.domain;

import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;

/**
 * AI에 보낼 가구 사진. 긴 변 {@value #SIDE}px로 다시 만든다.
 * 가구 종류·비율·주된 색은 작은 해상도({@code detail: low})로 충분하고, 그 이상은 토큰만 늘린다.
 */
public final class FurniturePhoto {

	public static final int SIDE = 512;
	private static final ScanImage.Errors ERRORS = new ScanImage.Errors(ErrorCode.FURNITURE_SCAN_INVALID_IMAGE,
		ErrorCode.FURNITURE_SCAN_TOO_LARGE);

	public static ScanImage normalize(byte[] content) {
		return ScanImage.normalize(content, SIDE, ERRORS);
	}

	private FurniturePhoto() {
	}
}
