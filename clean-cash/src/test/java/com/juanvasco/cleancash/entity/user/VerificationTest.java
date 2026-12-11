package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.exception.NeedToSendAgainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Email verification code")
class VerificationTest {

    private static final Instant NOW = Instant.parse("2026-06-15T18:00:00Z");

    private Verification verification() {
        return new Verification(UUID.randomUUID(), "ana@test.com", "123456", Duration.ofMinutes(15), NOW);
    }

    @Test
    @DisplayName("The right code verifies once and then the code is no longer active")
    void rightCode() {
        Verification v = verification();
        assertThat(v.verify("123456", NOW.plusSeconds(60))).isTrue();
        assertThat(v.isActive(NOW.plusSeconds(61))).isFalse();
    }

    @Test
    @DisplayName("Three wrong attempts expire the code")
    void attempts() {
        Verification v = verification();
        assertThat(v.verify("000000", NOW)).isFalse();
        assertThat(v.verify("000000", NOW)).isFalse();
        assertThat(v.isExpired(NOW)).isFalse();
        assertThat(v.verify("000000", NOW)).isFalse();
        assertThat(v.getAttempts()).isEqualTo(3);
        assertThat(v.isExpired(NOW)).isTrue();
    }

    @Test
    @DisplayName("An expired code asks to send a new one")
    void expired() {
        Verification v = verification();
        assertThatThrownBy(() -> v.verify("123456", NOW.plus(Duration.ofMinutes(16))))
                .isInstanceOf(NeedToSendAgainException.class);
    }

    @Test
    @DisplayName("A session accepts its token only while it is active")
    void session() {
        Session session = new Session(UUID.randomUUID(), "abc", Duration.ofHours(1), NOW);
        assertThat(session.accepts("abc", NOW.plusSeconds(10))).isTrue();
        assertThat(session.accepts("abd", NOW.plusSeconds(10))).isFalse();
        assertThat(session.accepts("abc", NOW.plus(Duration.ofHours(2)))).isFalse();
        session.expire(NOW.plusSeconds(20));
        assertThat(session.accepts("abc", NOW.plusSeconds(30))).isFalse();
    }

    @Test
    @DisplayName("A recovery link works once; a wrong token does not consume it")
    void recovery() {
        Recovery recovery = new Recovery(UUID.randomUUID(), "tok", Duration.ofMinutes(15), NOW);
        assertThat(recovery.validate("bad", NOW)).isFalse();
        assertThat(recovery.validate("tok", NOW)).isTrue();
        assertThat(recovery.validate("tok", NOW)).isFalse();
    }
}
