package com.juanvasco.cleancash.service.report;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Report data")
class ReportServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final Instant NOW = Instant.parse("2026-06-15T18:00:00Z");

    private static Transaction periodic(FinancialPeriod period, LocalDate start, LocalDate end) {
        return Transaction.register(UUID.randomUUID(), TransactionType.INCOME, 0, new BigDecimal("100"), period,
                false, start, end, "Nómina", null, NOW);
    }

    private static ReportItem item(LocalDate date, String amount) {
        return new ReportItem("x", 0, new BigDecimal(amount), date);
    }

    @Test
    @DisplayName("Recurring movements expand up to today or their end date")
    void expand() {
        List<ReportItem> monthly = ReportService.expand(periodic(FinancialPeriod.MONTHLY, LocalDate.of(2026, 3, 15), null), TODAY);
        assertThat(monthly).extracting(ReportItem::date).containsExactly(LocalDate.of(2026, 3, 15),
                LocalDate.of(2026, 4, 15), LocalDate.of(2026, 5, 15), LocalDate.of(2026, 6, 15));
        assertThat(monthly.get(0).title()).isEqualTo("Ingreso periodico: \"Nómina\"");

        List<ReportItem> ended = ReportService.expand(
                periodic(FinancialPeriod.WEEKLY, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 10)), TODAY);
        assertThat(ended).hasSize(2);

        Transaction unique = Transaction.register(UUID.randomUUID(), TransactionType.BILL, 3, BigDecimal.TEN, null,
                true, TODAY.plusDays(4), null, "Internet", null, NOW);
        assertThat(ReportService.expand(unique, TODAY)).singleElement()
                .satisfies(i -> assertThat(i.title()).isEqualTo("Internet"));
    }

    @Test
    @DisplayName("Monthly dates do not drift after a short month")
    void noDrift() {
        assertThat(PeriodicDates.between(LocalDate.of(2026, 1, 31), FinancialPeriod.MONTHLY, LocalDate.of(2026, 4, 30)))
                .containsExactly(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31),
                        LocalDate.of(2026, 4, 30));
        assertThat(PeriodicDates.between(LocalDate.of(2026, 6, 1), FinancialPeriod.BIWEEKLY, LocalDate.of(2026, 6, 29)))
                .hasSize(3);
        assertThat(PeriodicDates.between(TODAY, FinancialPeriod.DAILY, TODAY.minusDays(1))).isEmpty();
    }

    @Test
    @DisplayName("The date filter is inclusive and each side is optional")
    void filter() {
        ReportData data = new ReportData(List.of(item(TODAY.minusDays(10), "1"), item(TODAY, "2")),
                List.of(item(TODAY.minusDays(5), "3")));
        assertThat(ReportService.filter(data, TODAY.minusDays(5), null).bills()).hasSize(1);
        assertThat(ReportService.filter(data, null, TODAY.minusDays(5)).incomes()).hasSize(1);
        assertThat(ReportService.filter(data, TODAY.minusDays(10), TODAY).bills()).hasSize(2);
        assertThat(ReportService.filter(data, null, null)).isSameAs(data);
    }

    @Test
    @DisplayName("Summary: Spanish period texts, totals and savings rate")
    void summary() {
        ReportData data = new ReportData(List.of(item(LocalDate.of(2026, 1, 3), "600")),
                List.of(item(LocalDate.of(2026, 12, 2), "1000")));
        ReportSummary all = ReportSummary.build(data, null, null, "Ana", true, true, TODAY);
        assertThat(all.period()).isEqualTo("Todo tu historial (3 ene 2026 – 2 dic 2026)");
        assertThat(all.title()).isEqualTo("Gastos e ingresos");
        assertThat(all.balance()).isEqualByComparingTo("400");
        assertThat(all.savingsRate()).isEqualByComparingTo("40.0");

        assertThat(ReportSummary.build(data, LocalDate.of(2026, 5, 1), null, "Ana", true, false, TODAY).period())
                .isEqualTo("Desde el 1 may 2026");
        assertThat(ReportSummary.build(data, null, LocalDate.of(2026, 5, 1), "Ana", false, true, TODAY).period())
                .isEqualTo("Hasta el 1 may 2026");
        ReportSummary bills = ReportSummary.build(data, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "Ana",
                true, false, TODAY);
        assertThat(bills.period()).isEqualTo("1 ene 2026 – 31 ene 2026");
        assertThat(bills.title()).isEqualTo("Gastos");
        assertThat(bills.savingsRate()).isNull();
        assertThat(ReportSummary.build(new ReportData(null, null), null, null, "Ana", true, true, TODAY).period())
                .isEqualTo("Todo tu historial");
    }
}
