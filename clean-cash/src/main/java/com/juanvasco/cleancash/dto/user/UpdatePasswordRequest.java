package com.juanvasco.cleancash.dto.user;

import jakarta.validation.constraints.NotNull;

public record UpdatePasswordRequest(@NotNull String password, @NotNull String rePassword) {
}
