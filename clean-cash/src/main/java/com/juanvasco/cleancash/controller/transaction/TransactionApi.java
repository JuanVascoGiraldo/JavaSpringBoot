package com.juanvasco.cleancash.controller.transaction;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.transaction.ModifyTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.RegisterTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.TransactionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.UUID;

/**
 * OpenAPI documentation of the bill and income endpoints.
 * Every route exists twice, with {kind} = "bills" or "incomes".
 */
@Tag(name = "transactions", description = "Bills and incomes: unique, periodic or estimated")
@SecurityRequirement(name = "session")
public interface TransactionApi {

    String KIND = "\"bills\" or \"incomes\"";

    @Operation(summary = "Register a bill or an income",
            description = "Sending a period makes it recurring; with an end date it is estimated.")
    @ApiResponse(responseCode = "200", description = "Registered")
    @ApiResponse(responseCode = "400", description = "Recurring without period (code 2), end before start (3), "
            + "amount <= 0 (5) or concept not valid for the kind (2)")
    @ApiResponse(responseCode = "422", description = "Invalid title, description or amount")
    SuccessResponse register(UUID userId, @Parameter(description = KIND) TransactionKind kind,
                             RegisterTransactionRequest request);

    @Operation(summary = "Modify a bill or an income")
    @ApiResponse(responseCode = "200", description = "Modified")
    @ApiResponse(responseCode = "400", description = "Start after end (code 4) or invalid concept (2)")
    @ApiResponse(responseCode = "404", description = "Not found for this user and kind (code 1)")
    SuccessResponse modify(UUID userId, @Parameter(description = KIND) TransactionKind kind,
                           ModifyTransactionRequest request);

    @Operation(summary = "End a recurring bill or income today")
    @ApiResponse(responseCode = "200", description = "Finished")
    @ApiResponse(responseCode = "400", description = "Already finished (code 4) or not started yet (3)")
    @ApiResponse(responseCode = "404", description = "Not found (code 1)")
    SuccessResponse finish(UUID userId, @Parameter(description = KIND) TransactionKind kind, UUID id);

    @Operation(summary = "Delete a bill or an income (soft delete)")
    @ApiResponse(responseCode = "200", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Not found (code 1)")
    SuccessResponse delete(UUID userId, @Parameter(description = KIND) TransactionKind kind, UUID id);

    @Operation(summary = "List the bills or the incomes of the user",
            description = "Includes can_be_updated and can_be_finished for the frontend buttons.")
    List<TransactionResponse> list(UUID userId, @Parameter(description = KIND) TransactionKind kind);
}
