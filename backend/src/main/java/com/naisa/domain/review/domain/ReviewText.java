package com.naisa.domain.review.domain;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 리뷰 본문과 업체 답변의 공통 규칙. 서식 없는 글로만 저장하고 화면도 그대로 글자로 보여 준다. */
public final class ReviewText {

	public static final int MAX_LENGTH = 1000;

	private ReviewText() {
	}

	/** 앞뒤 공백을 지운다. 줄바꿈은 한 글자로 센다. */
	public static String require(String value, String field) {
		String text = value == null ? "" : value.strip().replace("\r\n", "\n");
		if (text.isEmpty() || text.length() > MAX_LENGTH) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) 1~" + MAX_LENGTH + "자로 입력해 주세요.");
		}
		return text;
	}
}
