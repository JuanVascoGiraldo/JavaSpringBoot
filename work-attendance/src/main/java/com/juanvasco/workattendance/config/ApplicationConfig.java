package com.juanvasco.workattendance.config;

import com.juanvasco.workattendance.service.AttendancePolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Application beans: the system {@link java.time.Clock} (replaced by a fixed clock in tests)
 * and the {@link com.juanvasco.workattendance.service.AttendancePolicy} built from application.yml.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AttendanceProperties.class)
public class ApplicationConfig {

    /** Injectable clock: tests replace it with a fixed one. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    AttendancePolicy attendancePolicy(AttendanceProperties properties) {
        return new AttendancePolicy(properties.timezone(), properties.checkInHour(),
                properties.checkOutHour(), properties.lateTolerance(), properties.absentAfter());
    }
}
