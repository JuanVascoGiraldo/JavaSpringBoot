package com.juanvasco.cleancash.dto.transaction;

import com.juanvasco.cleancash.entity.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StatementMovementResponse(
        LocalDate date,
        String title,
        String description,
        BigDecimal amount,
        TransactionType type,
        int concept,
        boolean ownTransfer,
        boolean alreadyImported) {
}
