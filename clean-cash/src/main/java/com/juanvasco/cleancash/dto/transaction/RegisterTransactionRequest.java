package com.juanvasco.cleancash.dto.transaction;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * New bill or income. If a period is sent the movement is recurring; if is_unique is true
 * it happens only once (period and end_date are ignored).
 */
public record RegisterTransactionRequest(
        @NotNull Integer concept,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
        FinancialPeriod period,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull @Size(min = 3, max = 50) String title,
        Boolean isUnique,
        @Size(min = 3, max = 200) String description) {
}
