package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.user.ProfileResponse;
import com.juanvasco.cleancash.dto.user.RegisterRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

/** OpenAPI documentation of the account endpoints. */
@Tag(name = "users", description = "Sign-up and profile")
public interface UserApi {

    @Operation(summary = "Create an account and send the email verification code")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiResponse(responseCode = "400", description = "Invalid name/username/password (codes 0-2), "
            + "reCAPTCHA failed (3), email (4) or username (5) already registered")
    @ApiResponse(responseCode = "422", description = "Missing fields or invalid email")
    SuccessResponse register(RegisterRequest request);

    @Operation(summary = "Profile of the logged-in user")
    @SecurityRequirement(name = "session")
    ProfileResponse profile(UUID userId);
}
