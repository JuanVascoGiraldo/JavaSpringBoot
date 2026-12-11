package com.juanvasco.cleancash.dto.user;

import com.juanvasco.cleancash.entity.user.Genre;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Sign-up. Name, username and password rules are checked in the service, because the
 * original API answers them with specific error codes (400) instead of a generic 422.
 */
public record RegisterRequest(
        @NotNull String name,
        @NotNull String lastName,
        @NotNull String username,
        @NotNull @Email String email,
        @NotNull String password,
        @NotNull String rePassword,
        String recaptchaToken,
        @NotNull LocalDate birthdate,
        Genre genre) {
}
