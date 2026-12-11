package com.juanvasco.cleancash.service.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One dated movement of a report. */
public record ReportItem(String title, int concept, BigDecimal amount, LocalDate date) {
}
