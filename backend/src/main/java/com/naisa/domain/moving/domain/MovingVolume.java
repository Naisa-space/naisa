package com.naisa.domain.moving.domain;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * 이삿짐 예상 부피 규칙. 치수는 워크스페이스 가구와 같은 mm로 저장하고 부피는 m³로 돌려준다.
 * 계산은 BigDecimal로 정확히 하고 반올림은 화면 표시 단계에서만 한다.
 */
public final class MovingVolume {

	public static final String DIMENSION_UNIT = "MM";
	public static final String VOLUME_UNIT = "M3";

	/** 1m³ = 1,000mm × 1,000mm × 1,000mm */
	private static final int MM3_TO_M3_SHIFT = 9;

	private MovingVolume() {
	}

	/** 세 치수가 모두 양수이고 수량이 양수일 때만 가로 × 깊이 × 높이 × 수량(m³)을 계산한다. */
	public static Optional<BigDecimal> cubicMeters(BigDecimal widthMm, BigDecimal depthMm, BigDecimal heightMm,
		int quantity) {
		if (!isPositive(widthMm) || !isPositive(depthMm) || !isPositive(heightMm) || quantity <= 0) {
			return Optional.empty();
		}
		BigDecimal cubicMillimeters = widthMm.multiply(depthMm).multiply(heightMm).multiply(BigDecimal.valueOf(quantity));
		return Optional.of(plain(cubicMillimeters.movePointLeft(MM3_TO_M3_SHIFT)));
	}

	/** 정밀도는 그대로 두고 끝의 0만 지운다. 10처럼 정수인 값이 1E+1로 직렬화되지 않게 scale을 0 이상으로 둔다. */
	public static BigDecimal plain(BigDecimal value) {
		BigDecimal stripped = value.stripTrailingZeros();
		return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
	}

	public static Optional<BigDecimal> cubicMeters(MovingItem item) {
		return cubicMeters(item.widthMm(), item.depthMm(), item.heightMm(), item.quantity());
	}

	private static boolean isPositive(BigDecimal value) {
		return value != null && value.signum() > 0;
	}
}
