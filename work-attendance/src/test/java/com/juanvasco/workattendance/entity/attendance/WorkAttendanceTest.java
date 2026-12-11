package com.juanvasco.workattendance.entity.attendance;

import com.juanvasco.workattendance.exception.CheckOutBeforeCheckInException;
import com.juanvasco.workattendance.service.AttendancePolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkAttendanceTest {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    private final AttendancePolicy policy = AttendancePolicy.defaults();
    private final UUID userId = UUID.randomUUID();

    private static Instant local(String date, String time) {
        return LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(MEXICO).toInstant();
    }

    @Nested
    @DisplayName("Registering checks")
    class RegisterCheck {

        @Test
        void checkInOnTimeOpensWorkday() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "08:55:00"), policy);

            assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.OPEN);
            assertThat(attendance.getAttendanceDate()).isEqualTo(LocalDate.parse("2026-04-10"));
            assertThat(attendance.isClosed()).isFalse();
        }

        @Test
        void checkOutClosesWorkdayAsComplete() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:00:00"), policy);

            attendance.registerCheck(CheckType.OUT, local("2026-04-10", "17:00:00"));

            assertThat(attendance.isClosed()).isTrue();
            assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.COMPLETE);
        }

        @Test
        void lateWorkdayStaysLateAfterCheckOut() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:40:00"), policy);

            attendance.registerCheck(CheckType.OUT, local("2026-04-10", "18:00:00"));

            assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.LATE);
        }

        @Test
        void repeatedCheckInDoesNotChangeWorkday() {
            Instant firstIn = local("2026-04-10", "09:00:00");
            WorkAttendance attendance = WorkAttendance.checkIn(userId, firstIn, policy);

            attendance.registerCheck(CheckType.IN, local("2026-04-10", "11:00:00"));

            assertThat(attendance.getCheckInTime()).isEqualTo(firstIn);
            assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.OPEN);
        }

        @Test
        void checkOutBeforeCheckInIsRejected() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:00:00"), policy);

            assertThatThrownBy(() -> attendance.registerCheck(CheckType.OUT, local("2026-04-10", "08:00:00")))
                    .isInstanceOf(CheckOutBeforeCheckInException.class);
        }
    }

    @Nested
    @DisplayName("Worked hours calculation")
    class WorkedTime {

        @Test
        void closedWorkdayUsesCheckOut() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:00:00"), policy);
            attendance.registerCheck(CheckType.OUT, local("2026-04-10", "17:30:00"));

            assertThat(attendance.workedTime(local("2026-04-12", "10:00:00"), policy))
                    .isEqualTo(Duration.ofHours(8).plusMinutes(30));
        }

        @Test
        void openWorkdayTodayCountsUntilNow() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:00:00"), policy);

            assertThat(attendance.workedTime(local("2026-04-10", "12:15:00"), policy))
                    .isEqualTo(Duration.ofHours(3).plusMinutes(15));
        }

        @Test
        void openWorkdayInThePastCountsUntilOfficialCheckOut() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "09:00:00"), policy);

            assertThat(attendance.workedTime(local("2026-04-11", "08:00:00"), policy))
                    .isEqualTo(Duration.ofHours(8));
        }

        @Test
        void absentWorkdayCountsZero() {
            WorkAttendance attendance = WorkAttendance.checkIn(userId, local("2026-04-10", "11:00:00"), policy);

            assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.ABSENT);
            assertThat(attendance.workedTime(local("2026-04-10", "15:00:00"), policy)).isZero();
        }
    }
}
