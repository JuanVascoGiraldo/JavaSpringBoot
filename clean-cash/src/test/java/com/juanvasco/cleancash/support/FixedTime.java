package com.juanvasco.cleancash.support;

import com.juanvasco.cleancash.config.TimeProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** TimeProvider frozen at a known instant, for deterministic tests. */
public final class FixedTime {

    public static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    private FixedTime() {
    }

    /** 2026-06-15 12:00 in Mexico City. */
    public static TimeProvider june15() {
        return at("2026-06-15T18:00:00Z");
    }

    public static TimeProvider at(String instant) {
        return new TimeProvider(Clock.fixed(Instant.parse(instant), MEXICO), MEXICO);
    }
}
