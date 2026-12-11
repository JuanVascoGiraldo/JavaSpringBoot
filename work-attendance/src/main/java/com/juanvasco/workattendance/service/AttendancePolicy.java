package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.entity.attendance.AttendanceStatus;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * Working hours and tolerance rules.
 * Everything is stored in UTC; times are converted to the local zone only to decide
 * the workday date and whether a check-in was on time, late or absent.
 * Registered as a bean in ApplicationConfig from application.yml.
 */
public final class AttendancePolicy {

    private final ZoneId zone;
    private final LocalTime checkInHour;
    private final LocalTime checkOutHour;
    private final Duration lateTolerance;
    private final Duration absentAfter;

    public AttendancePolicy(ZoneId zone, LocalTime checkInHour, LocalTime checkOutHour,
                            Duration lateTolerance, Duration absentAfter) {
        this.zone = Objects.requireNonNull(zone);
        this.checkInHour = Objects.requireNonNull(checkInHour);
        this.checkOutHour = Objects.requireNonNull(checkOutHour);
        this.lateTolerance = Objects.requireNonNull(lateTolerance);
        this.absentAfter = Objects.requireNonNull(absentAfter);
        if (absentAfter.compareTo(lateTolerance) < 0) {
            throw new IllegalArgumentException("absentAfter must be >= lateTolerance");
        }
    }

    /** Values from the technical test: check-in 9:00, check-out 17:00, late after 9:15, absent after 10:00. */
    public static AttendancePolicy defaults() {
        return new AttendancePolicy(ZoneId.of("America/Mexico_City"), LocalTime.of(9, 0),
                LocalTime.of(17, 0), Duration.ofMinutes(15), Duration.ofMinutes(60));
    }

    /** Workday date in local time. */
    public LocalDate workDate(Instant timestamp) {
        return timestamp.atZone(zone).toLocalDate();
    }

    /** Initial workday status based on the check-in time. */
    public AttendanceStatus statusForCheckIn(Instant checkIn) {
        ZonedDateTime local = checkIn.atZone(zone);
        ZonedDateTime expected = local.toLocalDate().atTime(checkInHour).atZone(zone);

        if (!local.isAfter(expected.plus(lateTolerance))) {
            return AttendanceStatus.OPEN;
        }
        if (!local.isAfter(expected.plus(absentAfter))) {
            return AttendanceStatus.LATE;
        }
        return AttendanceStatus.ABSENT;
    }

    /** Official check-out time of a workday, in UTC. */
    public Instant endOfWorkday(LocalDate workDate) {
        return workDate.atTime(checkOutHour).atZone(zone).toInstant();
    }
}
