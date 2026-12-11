package com.juanvasco.cleancash.dto.report;

import com.juanvasco.cleancash.entity.report.ReportType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** type_report: 0 = bills and incomes, 1 = bills, 2 = incomes. Dates are optional and inclusive. */
public record GenerateReportRequest(LocalDate fromDate, LocalDate toDate, @NotNull ReportType typeReport) {
}
