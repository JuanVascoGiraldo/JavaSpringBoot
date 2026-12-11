package com.juanvasco.cleancash.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.ZoneId;

/** Application settings (prefix "app" in application.yml). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue("America/Mexico_City") ZoneId timezone,
        @DefaultValue("http://localhost:3000") String frontendUrl,
        @DefaultValue Security security,
        @DefaultValue Mail mail,
        @DefaultValue Recaptcha recaptcha,
        @DefaultValue Anthropic anthropic) {

    public record Security(
            @DefaultValue("local-development-secret-change-me-32b") String jwtSecret,
            @DefaultValue("1") int sessionHours) {
    }

    public record Mail(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("no-reply@cleancash.local") String from) {
    }

    public record Recaptcha(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("https://www.google.com/recaptcha/api/siteverify") String url,
            @DefaultValue("") String secret) {
    }

    public record Anthropic(
            @DefaultValue("") String apiKey,
            @DefaultValue("claude-haiku-5-5") String model,
            @DefaultValue("https://api.anthropic.com") String baseUrl,
            @DefaultValue("240s") Duration timeout) {
    }
}
