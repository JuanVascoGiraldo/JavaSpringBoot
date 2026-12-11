package com.juanvasco.workattendance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Allowed origins for the frontend (prefix "app.cors"). */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
