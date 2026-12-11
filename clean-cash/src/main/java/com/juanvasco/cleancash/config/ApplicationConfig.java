package com.juanvasco.cleancash.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Application beans: the system clock and {@link TimeProvider} (replaced by a fixed
 * time in tests) and the typed {@link AppProperties}.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AppProperties.class)
public class ApplicationConfig {

    /** Injectable clock: tests replace it with a fixed one. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    TimeProvider timeProvider(Clock clock, AppProperties properties) {
        return new TimeProvider(clock, properties.timezone());
    }
}
