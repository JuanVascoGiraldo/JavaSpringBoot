package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.PasswordChangedResponse;
import com.juanvasco.cleancash.dto.user.PasswordResetConfirmRequest;
import com.juanvasco.cleancash.dto.user.PasswordResetRequest;
import com.juanvasco.cleancash.dto.user.UpdatePasswordRequest;
import com.juanvasco.cleancash.dto.user.ValidUntilResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

/** OpenAPI documentation of the password endpoints. Changing the password closes every session. */
@Tag(name = "passwords", description = "Password recovery by email link and password change")
public interface PasswordApi {

    @Operation(summary = "Send a password recovery link by email (valid for 15 minutes)")
    @ApiResponse(responseCode = "200", description = "Expiration date of the link")
    @ApiResponse(responseCode = "404", description = "Unknown email")
    ValidUntilResponse requestReset(PasswordResetRequest request);

    @Operation(summary = "Set a new password with the recovery link (single use)")
    @ApiResponse(responseCode = "200", description = "Password changed; the response field is \"succes\", the name the frontend reads")
    @ApiResponse(responseCode = "400", description = "Invalid or different passwords (codes 1-2), invalid or used link (code 2)")
    @ApiResponse(responseCode = "404", description = "Unknown recovery id")
    PasswordChangedResponse confirmReset(PasswordResetConfirmRequest request);

    @Operation(summary = "Change the password of the logged-in user")
    @SecurityRequirement(name = "session")
    @ApiResponse(responseCode = "200", description = "Password changed and all sessions closed")
    @ApiResponse(responseCode = "400", description = "Invalid or different passwords (codes 1-2)")
    PasswordChangedResponse update(UUID userId, UpdatePasswordRequest request);
}
