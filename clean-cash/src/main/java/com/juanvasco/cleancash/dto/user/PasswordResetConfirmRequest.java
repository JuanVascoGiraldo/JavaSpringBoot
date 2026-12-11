package com.juanvasco.cleancash.dto.user;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PasswordResetConfirmRequest(
        @NotNull UUID recoverId,
        @NotNull String recoverToken,
        @NotNull String password,
        @NotNull String rePassword) {
}
