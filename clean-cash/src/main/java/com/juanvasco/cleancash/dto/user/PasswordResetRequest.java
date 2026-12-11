package com.juanvasco.cleancash.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

public record PasswordResetRequest(@NotNull @Email String email) {
}
