package com.juanvasco.cleancash.service.report;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PDF report")
class PdfReportRendererTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private final PdfReportRenderer renderer = new PdfReportRenderer();

    private static ReportData sample() {
        List<ReportItem> bills = new ArrayList<>();
        List<ReportItem> incomes = new ArrayList<>();
        for (int month = 1; month <= 6; month++) {
            LocalDate date = LocalDate.of(2026, month, 5);
            incomes.add(new ReportItem("Nómina", 0, new BigDecimal("18000"), date));
            bills.add(new ReportItem("Renta", 2, new BigDecimal("7500"), date));
            bills.add(new ReportItem("Súper", 0, new BigDecimal("2300.50"), date.plusDays(3)));
            bills.add(new ReportItem("Netflix", 4, new BigDecimal("219"), date.plusDays(9)));
        }
        bills.add(new ReportItem("Abono a la meta \"Laptop\"", 99, new BigDecimal("1500"), TODAY));
        return new ReportData(bills, incomes);
    }

    private static String text(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        StringBuilder sb = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            sb.append(extractor.getTextFromPage(page)).append('\n');
        }
        return sb.toString();
    }

    @Test
    @DisplayName("A balance report has a summary, a bills section and an incomes section")
    void balanceReport() throws Exception {
        ReportData data = sample();
        ReportSummary summary = ReportSummary.build(data, null, null, "Ana López", true, true, TODAY);
        byte[] pdf = renderer.render(data, summary);

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        PdfReader reader = new PdfReader(pdf);
        assertThat(reader.getNumberOfPages()).isGreaterThanOrEqualTo(3);
        String text = text(pdf);
        assertThat(text).contains("Hola, Ana López")
                .contains("Tu reporte de gastos e ingresos")
                .contains("$108,000.00")
                .contains("Aportaciones a metas")
                .contains("Detalle de movimientos")
                .contains("Página 1 de " + reader.getNumberOfPages());

        // Kept for a visual check: target/report-sample.pdf
        Files.write(Path.of("target", "report-sample.pdf"), pdf);
    }

    @Test
    @DisplayName("An empty period still produces a readable report")
    void emptyReport() throws Exception {
        ReportData empty = new ReportData(List.of(), List.of());
        byte[] pdf = renderer.render(empty, ReportSummary.build(empty, TODAY, TODAY, "Ana", false, true, TODAY));
        assertThat(text(pdf)).contains("No hay movimientos registrados en este periodo");
        assertThat(new PdfReader(pdf).getNumberOfPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("Helpers: categories, months and short money labels")
    void helpers() {
        assertThat(PdfReportRenderer.conceptTitle(99, true)).isEqualTo("Aportaciones a metas");
        assertThat(PdfReportRenderer.conceptTitle(42, false)).isEqualTo("Otros");
        assertThat(PdfReportRenderer.byConcept(sample().bills(), true).get(0).getKey()).isEqualTo("Servicios básicos");
        assertThat(PdfReportRenderer.byMonth(sample())).hasSize(6).first()
                .satisfies(m -> assertThat(m.label()).isEqualTo("ene"));
        assertThat(PdfReportRenderer.shortMoney(25000)).isEqualTo("$25k");
        assertThat(PdfReportRenderer.shortMoney(2500)).isEqualTo("$2.5k");
        assertThat(PdfReportRenderer.shortMoney(250)).isEqualTo("$250");
        assertThat(PdfReportRenderer.niceStep(9000)).isEqualTo(2500);
        assertThat(PdfReportRenderer.plural(1)).isEqualTo("1 movimiento");
    }
}
