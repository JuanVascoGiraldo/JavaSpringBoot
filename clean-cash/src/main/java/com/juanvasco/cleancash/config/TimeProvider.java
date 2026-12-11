package com.juanvasco.cleancash.config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Single source of "now" and "today".
 * Timestamps are UTC; calendar dates (start/end of a transaction, payment dates) use the
 * user's local zone, so a movement registered at 11 p.m. in Mexico City stays on that day.
 */
public class TimeProvider {

    private final Clock clock;
    private final ZoneId zone;

    public TimeProvider(Clock clock, ZoneId zone) {
        this.clock = clock;
        this.zone = zone;
    }

    public Instant now() {
        return Instant.now(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    public ZoneId zone() {
        return zone;
    }
}
