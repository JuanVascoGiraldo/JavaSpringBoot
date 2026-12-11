package com.juanvasco.cleancash.dto.report;

import java.util.List;

/** Every bill and income as single dated movements (recurring ones expanded up to today). */
public record ReportsResponse(List<ReportItemResponse> bills, List<ReportItemResponse> incomes) {
}
