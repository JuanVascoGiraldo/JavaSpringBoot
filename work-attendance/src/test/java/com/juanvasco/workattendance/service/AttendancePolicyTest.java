package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.entity.attendance.AttendanceStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttendancePolicyTest {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    private final AttendancePolicy policy = AttendancePolicy.defaults();

    private static Instant local(String date, String time) {
        return LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(MEXICO).toInstant();
    }

    @ParameterizedTest(name = "check-in at {0} -> {1}")
    @CsvSource({
            "07:30:00, OPEN",
            "09:00:00, OPEN",
            "09:15:00, OPEN",
            "09:15:01, LATE",
            "10:00:00, LATE",
            "10:00:01, ABSENT",
            "13:00:00, ABSENT"
    })
    @DisplayName("Tolerance: on time until 9:15, late until 10:00, absent afterwards")
    void statusForCheckIn(String time, AttendanceStatus expected) {
        assertThat(policy.statusForCheckIn(local("2026-04-10", time))).isEqualTo(expected);
    }

    @Test
    @DisplayName("The workday date is the local date, not the UTC date")
    void workDateUsesLocalZone() {
        // 2026-04-11 01:30 UTC is still 2026-04-10 in Mexico City
        Instant lateNightUtc = Instant.parse("2026-04-11T01:30:00Z");
        assertThat(policy.workDate(lateNightUtc)).isEqualTo(LocalDate.parse("2026-04-10"));
    }

    @Test
    void endOfWorkdayIsFivePmLocal() {
        assertThat(policy.endOfWorkday(LocalDate.parse("2026-04-10")))
                .isEqualTo(local("2026-04-10", "17:00:00"));
    }

    @Test
    void rejectsInconsistentTolerances() {
        assertThatThrownBy(() -> new AttendancePolicy(MEXICO, LocalTime.of(9, 0), LocalTime.of(17, 0),
                Duration.ofMinutes(30), Duration.ofMinutes(10)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
