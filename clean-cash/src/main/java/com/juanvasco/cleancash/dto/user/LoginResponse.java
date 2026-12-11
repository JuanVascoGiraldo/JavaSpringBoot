package com.juanvasco.cleancash.dto.user;

import java.time.Instant;

public record LoginResponse(String jwt, Instant expirationDate) {
}
