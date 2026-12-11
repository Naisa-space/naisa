package com.naisa.global.security;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SecurityClockConfig {

	@Bean
	public Clock securityClock() {
		return Clock.systemUTC();
	}
}
