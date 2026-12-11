package com.juanvasco.cleancash.service.report;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Dates on which a recurring movement happens, from its start date up to a limit (inclusive). */
public final class PeriodicDates {

    private PeriodicDates() {
    }

    public static List<LocalDate> between(LocalDate start, FinancialPeriod period, LocalDate limit) {
        List<LocalDate> dates = new ArrayList<>();
        // Computed from the start date each time, so 31 jan -> 28 feb -> 31 mar (no drift)
        for (int n = 0; ; n++) {
            LocalDate date = occurrence(start, period, n);
            if (date.isAfter(limit)) {
                return dates;
            }
            dates.add(date);
        }
    }

    static LocalDate occurrence(LocalDate start, FinancialPeriod period, int n) {
        return switch (period) {
            case DAILY -> start.plusDays(n);
            case WEEKLY -> start.plusWeeks(n);
            case BIWEEKLY -> start.plusWeeks(2L * n);
            case MONTHLY -> start.plusMonths(n);
        };
    }
}
