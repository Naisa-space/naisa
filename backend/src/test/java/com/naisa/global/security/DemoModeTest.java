package com.naisa.global.security;

import com.naisa.global.config.DemoMode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import static org.assertj.core.api.Assertions.assertThat;

class DemoModeTest {
	@Configuration
	@DemoMode
	static class DemoOnly { }

	@Test
	void requiresAllowedProfileAndExplicitFlag() {
		for (String profile : new String[]{"local", "demo", "production"}) {
			for (boolean enabled : new boolean[]{true, false}) {
				new ApplicationContextRunner().withUserConfiguration(DemoOnly.class)
					.withPropertyValues("spring.profiles.active=" + profile, "naisa.demo.enabled=" + enabled)
					.run(context -> assertThat(context.containsBean("demoModeTest.DemoOnly"))
						.isEqualTo(enabled && !profile.equals("production")));
			}
		}
	}
}
