package com.juanvasco.cleancash.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReportItemResponse(String title, int concept, BigDecimal amount, LocalDate date) {
}
