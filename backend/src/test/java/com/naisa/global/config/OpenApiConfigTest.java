package com.naisa.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OpenApiConfigTest {

	@Test
	void exposesNaisaApiMetadata() {
		var openApi = new OpenApiConfig().openAPI();

		assertThat(openApi.getInfo().getTitle()).isEqualTo("나이사 API");
		assertThat(openApi.getInfo().getDescription()).contains("나이사");
		assertThat(openApi.getInfo().getVersion()).isEqualTo("v0.1");
	}
}
