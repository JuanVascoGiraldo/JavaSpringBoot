package com.juanvasco.cleancash.dto.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StatementSummaryResponse(
        String bank,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal reportedCharges,
        BigDecimal reportedCredits,
        BigDecimal detectedCharges,
        BigDecimal detectedCredits,
        Boolean totalsMatch) {
}
