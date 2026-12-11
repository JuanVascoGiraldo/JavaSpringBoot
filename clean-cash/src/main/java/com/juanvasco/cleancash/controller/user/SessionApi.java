package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.LoginRequest;
import com.juanvasco.cleancash.dto.user.LoginResponse;
import com.juanvasco.cleancash.dto.user.SessionValidationResponse;
import com.juanvasco.cleancash.dto.user.ValidateSessionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;
import java.util.UUID;

/** OpenAPI documentation of the session endpoints. */
@Tag(name = "sessions", description = "Login, logout and session validation")
public interface SessionApi {

    @Operation(summary = "Log in and get a session JWT (valid for 1 hour)",
            description = "A new login closes the previous sessions of the user.")
    @ApiResponse(responseCode = "200", description = "JWT and its expiration date")
    @ApiResponse(responseCode = "400", description = "Password with an invalid format (code 1) or wrong password (code 2)")
    @ApiResponse(responseCode = "404", description = "Unknown email")
    LoginResponse login(LoginRequest request);

    @Operation(summary = "Close the current session")
    @SecurityRequirement(name = "session")
    Map<String, Object> logout(UUID userId);

    @Operation(summary = "Check whether a session JWT is still valid",
            description = "Always 200; an invalid token returns valid=false and the zero user id.")
    SessionValidationResponse validate(ValidateSessionRequest request);
}
