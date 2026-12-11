package com.juanvasco.cleancash.service.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Main figures of a report, shared by the PDF and the email. */
public record ReportSummary(
        String name,
        String title,
        String period,
        boolean includeBills,
        boolean includeIncomes,
        BigDecimal totalIncomes,
        BigDecimal totalBills,
        int countIncomes,
        int countBills,
        LocalDate generatedAt) {

    public BigDecimal balance() {
        return totalIncomes.subtract(totalBills).setScale(2, RoundingMode.HALF_UP);
    }

    /** Percentage of the incomes that was not spent; null when it does not apply. */
    public BigDecimal savingsRate() {
        if (!includeIncomes || !includeBills || totalIncomes.signum() <= 0) {
            return null;
        }
        return balance().multiply(BigDecimal.valueOf(100)).divide(totalIncomes, 1, RoundingMode.HALF_UP);
    }

    public static ReportSummary build(ReportData data, LocalDate from, LocalDate to, String name,
                                      boolean includeBills, boolean includeIncomes, LocalDate generatedAt) {
        List<LocalDate> dates = Stream.concat(data.bills().stream(), data.incomes().stream())
                .map(ReportItem::date).toList();
        LocalDate start = from != null ? from : dates.stream().min(Comparator.naturalOrder()).orElse(null);
        LocalDate end = to != null ? to : dates.stream().max(Comparator.naturalOrder()).orElse(null);
        String period;
        if (from == null && to == null) {
            period = "Todo tu historial";
            if (start != null && end != null) {
                period += " (" + SpanishDates.format(start) + " – " + SpanishDates.format(end) + ")";
            }
        } else if (from != null && to != null) {
            period = SpanishDates.format(from) + " – " + SpanishDates.format(to);
        } else if (from != null) {
            period = "Desde el " + SpanishDates.format(from);
        } else {
            period = "Hasta el " + SpanishDates.format(to);
        }
        String title = includeBills && includeIncomes ? "Gastos e ingresos" : includeBills ? "Gastos" : "Ingresos";
        return new ReportSummary(name, title, period, includeBills, includeIncomes,
                sum(data.incomes()), sum(data.bills()), data.incomes().size(), data.bills().size(), generatedAt);
    }

    static BigDecimal sum(List<ReportItem> items) {
        return items.stream().map(ReportItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
