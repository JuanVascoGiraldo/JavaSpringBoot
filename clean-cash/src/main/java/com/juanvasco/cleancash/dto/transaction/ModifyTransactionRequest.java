package com.juanvasco.cleancash.dto.transaction;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ModifyTransactionRequest(
        @NotNull UUID transactionId,
        @NotNull @Size(min = 3, max = 50) String title,
        @NotNull Integer concept,
        @NotNull @Size(min = 3, max = 200) String description,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
        FinancialPeriod period) {
}
