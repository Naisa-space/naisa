package com.naisa.domain.chat.integration;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "naisa.ai")
public class AiProperties {
	private String provider = "gms";
	private URI baseUrl = URI.create("https://gms.ssafy.io/gmsapi/api.openai.com/v1");
	private String apiKey = "";
	private String model = "gpt-6.1-sol";
	private Duration connectTimeout = Duration.ofSeconds(5);
	private Duration responseTimeout = Duration.ofSeconds(45);
	private Duration agentTimeout = Duration.ofSeconds(55);
	private Duration streamGrace = Duration.ofSeconds(5);
	private boolean store = false;
	private int maxInputChars = 2_000;
	private int maxInputTokens = 8_000;
	private int maxOutputTokens = 1_200;
	private int maxToolCalls = 4;
	private int requestsPerMinute = 10;

	public boolean enabled() {
		return apiKey != null && !apiKey.isBlank();
	}

	public String getProvider() { return provider; }
	public void setProvider(String provider) { this.provider = provider; }
	public URI getBaseUrl() { return baseUrl; }
	public void setBaseUrl(URI baseUrl) {
		if (baseUrl == null || !baseUrl.isAbsolute() || !"https".equalsIgnoreCase(baseUrl.getScheme())
			|| baseUrl.getHost() == null || baseUrl.getHost().isBlank() || baseUrl.getUserInfo() != null
			|| baseUrl.getQuery() != null || baseUrl.getFragment() != null) {
			throw new IllegalArgumentException("AI base URL must be an absolute HTTPS URI without credentials, query, or fragment");
		}
		this.baseUrl = baseUrl;
	}
	public String getApiKey() { return apiKey; }
	public void setApiKey(String apiKey) { this.apiKey = apiKey; }
	public String getModel() { return model; }
	public void setModel(String model) { this.model = model; }
	public Duration getConnectTimeout() { return connectTimeout; }
	public void setConnectTimeout(Duration connectTimeout) {
		this.connectTimeout = positive(connectTimeout, "connect timeout");
	}
	public Duration getResponseTimeout() { return responseTimeout; }
	public void setResponseTimeout(Duration responseTimeout) {
		this.responseTimeout = positive(responseTimeout, "response timeout");
	}
	public Duration getAgentTimeout() { return agentTimeout; }
	public void setAgentTimeout(Duration agentTimeout) { this.agentTimeout = positive(agentTimeout, "agent timeout"); }
	public Duration getStreamGrace() { return streamGrace; }
	public void setStreamGrace(Duration streamGrace) { this.streamGrace = positive(streamGrace, "stream grace"); }
	public boolean isStore() { return store; }
	public void setStore(boolean store) { this.store = store; }
	public int getMaxInputChars() { return maxInputChars; }
	public void setMaxInputChars(int maxInputChars) { this.maxInputChars = maxInputChars; }
	public int getMaxInputTokens() { return maxInputTokens; }
	public void setMaxInputTokens(int maxInputTokens) { this.maxInputTokens = maxInputTokens; }
	public int getMaxOutputTokens() { return maxOutputTokens; }
	public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }
	public int getMaxToolCalls() { return maxToolCalls; }
	public void setMaxToolCalls(int maxToolCalls) { this.maxToolCalls = maxToolCalls; }
	public int getRequestsPerMinute() { return requestsPerMinute; }
	public void setRequestsPerMinute(int requestsPerMinute) { this.requestsPerMinute = requestsPerMinute; }

	private static Duration positive(Duration value, String name) {
		if (value == null || value.isZero() || value.isNegative()) {
			throw new IllegalArgumentException(name + " must be positive");
		}
		return value;
	}
}
