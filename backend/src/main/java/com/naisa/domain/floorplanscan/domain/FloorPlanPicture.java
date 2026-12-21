package com.naisa.domain.floorplanscan.domain;

import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;

/**
 * AI에 보낼 평면도. 긴 변 {@value #SIDE}px로 다시 만든다.
 * 가구 사진(512px)보다 크게 두는 이유: 문 열림 호와 창의 얇은 선이 512px에서는 뭉개진다.
 * 1024px면 OpenAI 계열 {@code detail: high}에서 짧은 변이 768px 이하라 타일 4장(약 765토큰)을 넘지 않는다.
 */
public final class FloorPlanPicture {

	public static final int SIDE = 1024;
	private static final ScanImage.Errors ERRORS = new ScanImage.Errors(ErrorCode.FLOOR_PLAN_SCAN_INVALID_IMAGE,
		ErrorCode.FLOOR_PLAN_SCAN_TOO_LARGE);

	public static ScanImage normalize(byte[] content) {
		return ScanImage.normalize(content, SIDE, ERRORS);
	}

	private FloorPlanPicture() {
	}
}
