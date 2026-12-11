package com.juanvasco.cleancash.dto.goal;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Savings goal. Specific amount: only "amount". Periodic: "amount" per period,
 * "period" (weekly, biweekly or monthly) and "amount_period" (number of payments).
 */
public record CreateGoalRequest(
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
        FinancialPeriod period,
        @NotNull LocalDate startDate,
        Integer amountPeriod,
        @NotNull @Size(min = 3, max = 50) String title,
        @Size(min = 3, max = 200) String description) {
}
