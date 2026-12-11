package com.juanvasco.cleancash.service.statement;

import com.juanvasco.cleancash.entity.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Movement found in a bank statement, before the user confirms it.
 * ownTransfer marks money moved between accounts of the same person (e.g. paying the credit card):
 * it is not a real bill or income, so the frontend proposes it unchecked.
 */
public record StatementMovement(
        LocalDate date,
        String title,
        String description,
        BigDecimal amount,
        TransactionType type,
        int concept,
        boolean ownTransfer) {
}
