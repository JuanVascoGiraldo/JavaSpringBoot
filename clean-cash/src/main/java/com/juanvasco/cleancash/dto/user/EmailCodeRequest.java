package com.juanvasco.cleancash.dto.user;

import jakarta.validation.constraints.NotNull;

/** Verification code received by email. */
public record EmailCodeRequest(@NotNull String value) {
}
