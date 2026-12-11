package com.juanvasco.cleancash.controller.transaction;

import com.juanvasco.cleancash.dto.transaction.ImportMovementsRequest;
import com.juanvasco.cleancash.dto.transaction.ImportMovementsResponse;
import com.juanvasco.cleancash.dto.transaction.StatementRequest;
import com.juanvasco.cleancash.dto.transaction.StatementResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

/** OpenAPI documentation of the bank statement import (see docs/estados-de-cuenta.md). */
@Tag(name = "bank statements", description = "Read a bank statement PDF with Claude and import its movements")
@SecurityRequirement(name = "session")
public interface StatementApi {

    @Operation(summary = "Read a bank statement PDF and return its movements for review",
            description = "The PDF is sent in base64 (plain or as a data URL), up to 3 MB. Nothing is saved.")
    @ApiResponse(responseCode = "200", description = "Movements, summary and which ones were already imported")
    @ApiResponse(responseCode = "400", description = "Not a readable PDF (code 20)")
    @ApiResponse(responseCode = "413", description = "PDF larger than 3 MB (code 21)")
    @ApiResponse(responseCode = "503", description = "Claude not configured or not available (code 22)")
    StatementResponse read(UUID userId, StatementRequest request);

    @Operation(summary = "Import the movements confirmed by the user",
            description = "Movements already imported from the same statement (group_id) are skipped.")
    @ApiResponse(responseCode = "200", description = "Number of imported and skipped movements")
    @ApiResponse(responseCode = "400", description = "More than 300 movements (code 23)")
    @ApiResponse(responseCode = "422", description = "Invalid movement, concept or group_id")
    ImportMovementsResponse importMovements(UUID userId, ImportMovementsRequest request);
}
