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
	public void setBaseUrl(URI baseUrl) { this.baseUrl = baseUrl; }
	public String getApiKey() { return apiKey; }
	public void setApiKey(String apiKey) { this.apiKey = apiKey; }
	public String getModel() { return model; }
	public void setModel(String model) { this.model = model; }
	public Duration getConnectTimeout() { return connectTimeout; }
	public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = connectTimeout; }
	public Duration getResponseTimeout() { return responseTimeout; }
	public void setResponseTimeout(Duration responseTimeout) { this.responseTimeout = responseTimeout; }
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
}
