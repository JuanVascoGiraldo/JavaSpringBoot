package com.juanvasco.workattendance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record CheckResponse(boolean success, UUID userId, int type, Instant timestamp) {
}
