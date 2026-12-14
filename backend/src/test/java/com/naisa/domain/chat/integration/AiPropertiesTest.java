package com.naisa.domain.chat.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;

import org.junit.jupiter.api.Test;

class AiPropertiesTest {

	@Test
	void rejectsHttpAndNonNetworkBaseUrls() {
		AiProperties properties = new AiProperties();

		assertThatThrownBy(() -> properties.setBaseUrl(URI.create("http://gms.example/v1")))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> properties.setBaseUrl(URI.create("https://key@gms.example/v1")))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> properties.setBaseUrl(URI.create("/v1")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void acceptsAnAbsoluteHttpsBaseUrl() {
		AiProperties properties = new AiProperties();
		URI uri = URI.create("https://gms.ssafy.io/gmsapi/api.openai.com/v1");

		properties.setBaseUrl(uri);

		assertThat(properties.getBaseUrl()).isEqualTo(uri);
	}
}
