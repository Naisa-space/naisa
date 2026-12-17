package com.naisa.domain.moving.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MovingVolumeTest {

	@Test
	void convertsCubicMillimetersToCubicMetersWithoutRounding() {
		// 1000 × 1000 × 1000 mm = 1 m³
		assertThat(MovingVolume.cubicMeters(mm("1000"), mm("1000"), mm("1000"), 1)).contains(new BigDecimal("1"));
		// 400.5 × 300 × 250 × 3 mm = 90,112,500 mm³
		assertThat(MovingVolume.cubicMeters(mm("400.5"), mm("300"), mm("250"), 3))
			.contains(new BigDecimal("0.0901125"));
		// 소수 셋째 자리 치수도 잘리지 않는다: 0.001³ mm³ = 1e-18 m³
		assertThat(MovingVolume.cubicMeters(mm("0.001"), mm("0.001"), mm("0.001"), 1))
			.contains(new BigDecimal("0.000000000000000001"));
	}

	@Test
	void multipliesByQuantity() {
		assertThat(MovingVolume.cubicMeters(mm("1800"), mm("800"), mm("900"), 2)).contains(new BigDecimal("2.592"));
	}

	@Test
	void missingOrNonPositiveDimensionsAreNotEstimated() {
		assertThat(MovingVolume.cubicMeters(null, mm("1"), mm("1"), 1)).isEmpty();
		assertThat(MovingVolume.cubicMeters(mm("1"), null, mm("1"), 1)).isEmpty();
		assertThat(MovingVolume.cubicMeters(mm("1"), mm("1"), null, 1)).isEmpty();
		assertThat(MovingVolume.cubicMeters(mm("0"), mm("1"), mm("1"), 1)).isEmpty();
		assertThat(MovingVolume.cubicMeters(mm("1"), mm("-1"), mm("1"), 1)).isEmpty();
		assertThat(MovingVolume.cubicMeters(mm("1"), mm("1"), mm("1"), 0)).isEmpty();
	}

	@Test
	void wholeCubicMetersStayInPlainNotation() {
		BigDecimal tenCubicMeters = MovingVolume.cubicMeters(mm("2000"), mm("5000"), mm("1000"), 1).orElseThrow();
		assertThat(tenCubicMeters.toString()).isEqualTo("10");
		assertThat(MovingVolume.plain(new BigDecimal("0.000")).toString()).isEqualTo("0");
	}

	private static BigDecimal mm(String value) {
		return new BigDecimal(value);
	}
}
