package com.juanvasco.cleancash.security;

import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.entity.user.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Session JWT")
class JwtServiceTest {

    static AppProperties properties(String secret) {
        return new AppProperties(ZoneId.of("America/Mexico_City"), "http://localhost:3000",
                new AppProperties.Security(secret, 1), new AppProperties.Mail(false, "x@test"),
                new AppProperties.Recaptcha(false, "http://recaptcha", ""),
                new AppProperties.Anthropic("", "model", "http://anthropic", Duration.ofSeconds(5)));
    }

    private final JwtService jwt = new JwtService(properties("0123456789abcdef0123456789abcdef"));
    private final Session session = new Session(UUID.randomUUID(), "token-123", Duration.ofHours(1),
            Instant.parse("2026-06-15T18:00:00Z"));

    @Test
    @DisplayName("A signed token round-trips with the same claims as the Python version")
    void roundTrip() {
        String token = jwt.sign(SessionClaims.of(session));

        SessionClaims claims = jwt.verify(token).orElseThrow();
        assertThat(claims.sessionId()).isEqualTo(session.getId());
        assertThat(claims.userUuid()).isEqualTo(session.getUserId());
        assertThat(claims.token()).isEqualTo("token-123");
        assertThat(claims.hasValidSignature()).isTrue();
        assertThat(claims.signature()).hasSize(64);
    }

    @Test
    @DisplayName("Tokens signed with another key, altered or malformed are rejected")
    void rejectsInvalidTokens() {
        String token = jwt.sign(SessionClaims.of(session));
        JwtService other = new JwtService(properties("another-secret-with-at-least-32-bytes!"));

        assertThat(other.verify(token)).isEmpty();
        assertThat(jwt.verify(token.substring(0, token.length() - 2) + "xx")).isEmpty();
        assertThat(jwt.verify("not.a.jwt")).isEmpty();
        assertThat(jwt.verify("")).isEmpty();
    }

    @Test
    @DisplayName("A signature that does not belong to the session id is detected")
    void wrongSignature() {
        SessionClaims claims = SessionClaims.of(session);
        SessionClaims forged = new SessionClaims(claims.id(), claims.token(), claims.userId(), claims.expireAt(),
                claims.createdAt(), claims.updatedAt(), "0".repeat(64));
        assertThat(jwt.verify(jwt.sign(forged)).orElseThrow().hasValidSignature()).isFalse();
    }

    @Test
    @DisplayName("Secrets shorter than 32 bytes are refused at startup")
    void shortSecret() {
        assertThatThrownBy(() -> new JwtService(properties("short"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("The Authorization header accepts JWT, Bearer or the bare token")
    void schemes() {
        assertThat(SessionValidator.stripScheme("JWT abc")).isEqualTo("abc");
        assertThat(SessionValidator.stripScheme("bearer abc")).isEqualTo("abc");
        assertThat(SessionValidator.stripScheme("  abc ")).isEqualTo("abc");
    }
}
