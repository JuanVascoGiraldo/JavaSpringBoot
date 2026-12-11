package com.juanvasco.cleancash.service.statement;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Totals printed by the bank (if any) and totals of the detected movements. */
public record StatementSummary(
        String bank,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal reportedCharges,
        BigDecimal reportedCredits,
        BigDecimal detectedCharges,
        BigDecimal detectedCredits) {

    /** Max difference (in pesos) to consider that two totals match. */
    public static final BigDecimal TOTALS_TOLERANCE = BigDecimal.ONE;

    /** True if the detected totals match the bank totals; null when there is nothing to compare. */
    public Boolean totalsMatch() {
        Boolean result = null;
        if (reportedCharges != null) {
            result = withinTolerance(reportedCharges, detectedCharges);
        }
        if (reportedCredits != null) {
            boolean credits = withinTolerance(reportedCredits, detectedCredits);
            result = result == null ? credits : result && credits;
        }
        return result;
    }

    private static boolean withinTolerance(BigDecimal reported, BigDecimal detected) {
        return reported.subtract(detected).abs().compareTo(TOTALS_TOLERANCE) <= 0;
    }
}
