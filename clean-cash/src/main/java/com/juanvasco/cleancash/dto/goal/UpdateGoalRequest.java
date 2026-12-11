package com.juanvasco.cleancash.dto.goal;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record UpdateGoalRequest(
        @NotNull UUID id,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
        FinancialPeriod period,
        Integer amountPeriod,
        @NotNull @Size(min = 3, max = 50) String title,
        @Size(min = 3, max = 200) String description) {
}
