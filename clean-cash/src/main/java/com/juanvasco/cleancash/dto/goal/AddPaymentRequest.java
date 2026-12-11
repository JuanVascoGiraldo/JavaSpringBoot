package com.juanvasco.cleancash.dto.goal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record AddPaymentRequest(
        @NotNull UUID id,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount) {
}
