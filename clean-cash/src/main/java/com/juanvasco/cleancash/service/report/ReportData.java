package com.juanvasco.cleancash.service.report;

import java.util.List;

/** Dated bills and incomes of a report (recurring movements already expanded). */
public record ReportData(List<ReportItem> bills, List<ReportItem> incomes) {

    public ReportData {
        bills = bills == null ? List.of() : List.copyOf(bills);
        incomes = incomes == null ? List.of() : List.copyOf(incomes);
    }
}
