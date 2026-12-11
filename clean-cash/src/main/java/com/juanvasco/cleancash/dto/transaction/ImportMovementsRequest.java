package com.juanvasco.cleancash.dto.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/** Movements confirmed by the user. group_id is the statement hash returned by /statement. */
public record ImportMovementsRequest(
        @Pattern(regexp = "^[0-9a-f]{64}$") String groupId,
        @NotNull List<@Valid @NotNull ImportMovementRequest> movements) {
}
