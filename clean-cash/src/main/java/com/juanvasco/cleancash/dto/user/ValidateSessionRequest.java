package com.juanvasco.cleancash.dto.user;

import jakarta.validation.constraints.NotNull;

public record ValidateSessionRequest(@NotNull String token) {
}
