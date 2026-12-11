package com.juanvasco.cleancash.service.report;

import java.time.LocalDate;
import java.util.List;

/** Short Spanish dates used in the reports: "2 dic 2026". */
public final class SpanishDates {

    public static final List<String> MONTHS = List.of(
            "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic");

    private SpanishDates() {
    }

    public static String format(LocalDate date) {
        return date.getDayOfMonth() + " " + MONTHS.get(date.getMonthValue() - 1) + " " + date.getYear();
    }
}
