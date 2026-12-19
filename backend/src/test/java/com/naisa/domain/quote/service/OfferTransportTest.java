package com.naisa.domain.quote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.naisa.domain.quote.domain.VehicleSize;
import com.naisa.global.exception.BusinessException;

class OfferTransportTest {

	@Test
	void acceptsCountsInRangeOnly() {
		OfferTransport transport = new OfferTransport(VehicleSize.TON_5, 1, 3);
		assertThat(transport.validated()).isEqualTo(transport);
		for (OfferTransport bad : new OfferTransport[] {new OfferTransport(null, 1, 1),
			new OfferTransport(VehicleSize.TON_1, 0, 1), new OfferTransport(VehicleSize.TON_1, 11, 1),
			new OfferTransport(VehicleSize.TON_1, 1, 0), new OfferTransport(VehicleSize.TON_1, 1, 31)}) {
			assertThatThrownBy(bad::validated).isInstanceOf(BusinessException.class);
		}
	}
}
