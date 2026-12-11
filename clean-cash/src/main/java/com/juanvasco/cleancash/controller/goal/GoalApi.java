package com.juanvasco.cleancash.controller.goal;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.goal.AddPaymentRequest;
import com.juanvasco.cleancash.dto.goal.CreateGoalRequest;
import com.juanvasco.cleancash.dto.goal.GoalResponse;
import com.juanvasco.cleancash.dto.goal.UpdateGoalRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.UUID;

/** OpenAPI documentation of the savings goal endpoints. */
@Tag(name = "goals", description = "Savings goals and their payments")
@SecurityRequirement(name = "session")
public interface GoalApi {

    @Operation(summary = "Create a savings goal",
            description = "Specific amount: only amount. Periodic: amount per payment, period and amount_period.")
    @ApiResponse(responseCode = "200", description = "Created")
    @ApiResponse(responseCode = "400", description = "Period and amount_period not sent together, or daily goal (code 2)")
    SuccessResponse create(UUID userId, CreateGoalRequest request);

    @Operation(summary = "Update a goal")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "404", description = "Goal not found (code 1)")
    SuccessResponse update(UUID userId, UpdateGoalRequest request);

    @Operation(summary = "Delete a goal (soft delete)")
    @ApiResponse(responseCode = "200", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Goal not found (code 1)")
    SuccessResponse delete(UUID userId, UUID id);

    @Operation(summary = "End a goal today")
    @ApiResponse(responseCode = "200", description = "Finished")
    @ApiResponse(responseCode = "400", description = "Already finished (code 1) or not started yet (3)")
    SuccessResponse finish(UUID userId, UUID id);

    @Operation(summary = "Add a payment to a goal in progress",
            description = "Reaching the target completes and closes the goal.")
    @ApiResponse(responseCode = "200", description = "Payment added")
    @ApiResponse(responseCode = "400", description = "Goal not in progress (code 1) or amount <= 0 (5)")
    SuccessResponse addPayment(UUID userId, AddPaymentRequest request);

    @Operation(summary = "Delete a payment of a goal in progress")
    @ApiResponse(responseCode = "200", description = "Payment deleted")
    @ApiResponse(responseCode = "400", description = "Goal not in progress (code 1)")
    @ApiResponse(responseCode = "404", description = "Payment not found (code 404)")
    SuccessResponse deletePayment(UUID userId, UUID goalId, UUID paymentId);

    @Operation(summary = "List the goals with their progress and payments")
    List<GoalResponse> list(UUID userId);
}
