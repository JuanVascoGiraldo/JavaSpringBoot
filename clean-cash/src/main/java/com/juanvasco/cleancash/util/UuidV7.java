package com.juanvasco.cleancash.util;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Time-ordered UUID (RFC 9562, version 7), the same kind of ids the Python version created
 * with uuid7. Ordered ids keep primary key indexes compact in PostgreSQL.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID generate() {
        return generate(Instant.now());
    }

    public static UUID generate(Instant instant) {
        long millis = instant.toEpochMilli();
        long randA = RANDOM.nextInt(1 << 12);
        long mostSig = (millis << 16) | (0x7L << 12) | randA;
        long leastSig = (RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(mostSig, leastSig);
    }
}
