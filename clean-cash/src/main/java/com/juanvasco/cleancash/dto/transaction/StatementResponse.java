package com.juanvasco.cleancash.dto.transaction;

import java.util.List;

/** Movements read from the statement, for the user to review before importing them. */
public record StatementResponse(
        String groupId,
        List<StatementMovementResponse> movements,
        StatementSummaryResponse summary,
        int alreadyImported) {
}
