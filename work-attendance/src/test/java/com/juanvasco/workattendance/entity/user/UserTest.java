package com.juanvasco.workattendance.entity.user;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    private final Instant now = Instant.parse("2026-04-10T15:00:00Z");

    @Test
    void normalizesEmailAndRemovesDuplicatedAreas() {
        User user = new User("U100", "Ana", "López", "  Ana.Lopez@Mail.com ", Role.USER,
                List.of(Area.IT, Area.FINANCE, Area.IT), null, now);

        assertThat(user.getEmail()).isEqualTo("ana.lopez@mail.com");
        assertThat(user.getAreas()).containsExactly(Area.IT, Area.FINANCE);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getId()).isNotNull();
    }

    @Test
    void requiresAtLeastOneArea() {
        assertThatThrownBy(() -> new User("U1", "A", "B", "a@b.com", Role.USER, List.of(), null, now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void verifiesEmployeeNumber() {
        User user = new User("U100", "Ana", "López", "ana@mail.com", Role.USER, List.of(Area.IT), null, now);

        assertThat(user.verifyEmployeeNumber("U100")).isTrue();
        assertThat(user.verifyEmployeeNumber(" U100 ")).isTrue();
        assertThat(user.verifyEmployeeNumber("U101")).isFalse();
        assertThat(user.verifyEmployeeNumber(null)).isFalse();
    }
}
