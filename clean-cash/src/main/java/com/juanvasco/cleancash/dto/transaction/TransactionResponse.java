package com.juanvasco.cleancash.dto.transaction;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.transaction.TransactionSubtype;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        int concept,
        BigDecimal amount,
        FinancialPeriod period,
        LocalDate startDate,
        LocalDate endDate,
        String title,
        boolean isUnique,
        String description,
        TransactionSubtype subtype,
        boolean canBeUpdated,
        boolean canBeFinished) {
}
