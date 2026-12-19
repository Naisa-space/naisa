package com.naisa.domain.review.domain;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 서비스 평점. 원문에 기준이 없어 1~5점 정수로 정했다. */
public final class Rating {

	public static final int MIN = 1;
	public static final int MAX = 5;

	private Rating() {
	}

	public static int require(int value) {
		if (value < MIN || value > MAX) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "평점은 " + MIN + "~" + MAX + "점 정수로 골라 주세요.");
		}
		return value;
	}
}
