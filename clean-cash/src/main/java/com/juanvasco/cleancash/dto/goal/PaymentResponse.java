package com.juanvasco.cleancash.dto.goal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaymentResponse(UUID id, BigDecimal amount, LocalDate date) {
}
