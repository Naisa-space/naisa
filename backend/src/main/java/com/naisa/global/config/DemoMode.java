package com.naisa.global.config;

import java.lang.annotation.*;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Profile("local | demo")
@ConditionalOnProperty(name = "naisa.demo.enabled", havingValue = "true")
public @interface DemoMode {
}
