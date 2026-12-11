package com.juanvasco.cleancash.service.statement;

import java.util.List;

/** Movements and summary read from one bank statement. */
public record StatementResult(List<StatementMovement> movements, StatementSummary summary) {
}
