package com.juanvasco.cleancash.dto.user;

import java.time.Instant;
import java.util.UUID;

/** An invalid session answers with the zero UUID and year 1, so the response always has the same shape. */
public record SessionValidationResponse(UUID userId, Instant validUntil, boolean valid) {

    private static final UUID NO_USER = new UUID(0, 0);
    private static final Instant NO_DATE = Instant.parse("0001-01-01T00:00:00Z");

    public static SessionValidationResponse invalid() {
        return new SessionValidationResponse(NO_USER, NO_DATE, false);
    }
}
