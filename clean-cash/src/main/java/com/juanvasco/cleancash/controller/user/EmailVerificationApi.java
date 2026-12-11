package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.EmailCodeRequest;
import com.juanvasco.cleancash.dto.user.ValidResponse;
import com.juanvasco.cleancash.dto.user.ValidUntilResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

/** OpenAPI documentation of the email verification endpoints. */
@Tag(name = "email verification", description = "6-digit code, valid for 15 minutes, 3 attempts")
@SecurityRequirement(name = "session")
public interface EmailVerificationApi {

    @Operation(summary = "Send (or resend) the email verification code",
            description = "If the current code is still active, the same code is sent again.")
    @ApiResponse(responseCode = "200", description = "Expiration date of the code")
    @ApiResponse(responseCode = "400", description = "Email already verified (code 1)")
    ValidUntilResponse send(UUID userId);

    @Operation(summary = "Validate the email verification code")
    @ApiResponse(responseCode = "200", description = "valid=true if the code was right; a wrong code uses one attempt")
    @ApiResponse(responseCode = "401", description = "No active code: expired or 3 wrong attempts (code 1)")
    ValidResponse validate(UUID userId, EmailCodeRequest request);
}
