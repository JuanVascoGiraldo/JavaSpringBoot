package com.juanvasco.cleancash.service.report;

import com.lowagie.text.BadElementException;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import com.juanvasco.cleancash.util.Money;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * PDF report with the CleanCash visual identity (OpenPDF).
 * <ol>
 *   <li>Summary: period, indicators (incomes, bills, balance), incomes vs bills per month and highlights.</li>
 *   <li>Bills: bars per category and the detail of every movement.</li>
 *   <li>Incomes: bars per category and the detail of every movement.</li>
 * </ol>
 */
@Component
public class PdfReportRenderer {

    // App palette (same colors as the frontend theme)
    static final Color GREEN_900 = new Color(0x13302A);
    static final Color GREEN_700 = new Color(0x2F7A4F);
    static final Color GREEN_500 = new Color(0x3BAA5D);
    static final Color GREEN_100 = new Color(0xD6F0DF);
    static final Color GREEN_50 = new Color(0xEEF9F2);
    static final Color INK_800 = new Color(0x1F2A26);
    static final Color INK_500 = new Color(0x64776F);
    static final Color INK_200 = new Color(0xD5DDD9);
    static final Color INK_50 = new Color(0xF5F7F6);
    static final Color RED_600 = new Color(0xC0392B);
    static final Color RED_50 = new Color(0xFDECEA);

    private static final float MARGIN = 54f;
    private static final float CONTENT_W = PageSize.LETTER.getWidth() - 2 * MARGIN;

    static final Map<Integer, String> BILL_CONCEPTS = Map.ofEntries(
            Map.entry(0, "Comida"), Map.entry(1, "Transporte"), Map.entry(2, "Servicios básicos"),
            Map.entry(3, "Internet y telefonía"), Map.entry(4, "Entretenimiento"), Map.entry(5, "Educación"),
            Map.entry(6, "Salud"), Map.entry(7, "Ropa y calzado"), Map.entry(8, "Deudas y préstamos"),
            Map.entry(9, "Mascotas"), Map.entry(10, "Impuestos"), Map.entry(11, "Otros"),
            Map.entry(99, "Aportaciones a metas"));
    static final Map<Integer, String> INCOME_CONCEPTS = Map.ofEntries(
            Map.entry(0, "Salario"), Map.entry(1, "Bonos"), Map.entry(2, "Ventas de productos"),
            Map.entry(3, "Servicios profesionales"), Map.entry(4, "Intereses bancarios"), Map.entry(5, "Premios"),
            Map.entry(6, "Apoyo familiar"), Map.entry(7, "Otros"), Map.entry(99, "Retiro de metas"));

    private final BaseFont regular;
    private final BaseFont bold;
    private final byte[] logo;

    public PdfReportRenderer() {
        try {
            this.regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
            this.bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Could not load the PDF fonts", ex);
        }
        this.logo = loadLogo();
    }

    public byte[] render(ReportData data, ReportSummary summary) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.LETTER, MARGIN, MARGIN, 76f, 61f);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new PageFrame(summary));
            document.addTitle("Reporte de " + summary.title().toLowerCase() + " · CleanCash");
            document.addAuthor("CleanCash");
            document.addSubject(summary.period());
            document.open();

            cover(document, writer, data, summary);
            if (summary.includeBills()) {
                document.newPage();
                section(document, writer, "Gastos", data.bills(), true);
            }
            if (summary.includeIncomes()) {
                document.newPage();
                section(document, writer, "Ingresos", data.incomes(), false);
            }
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not build the PDF report", ex);
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ data

    static String conceptTitle(int concept, boolean bill) {
        return (bill ? BILL_CONCEPTS : INCOME_CONCEPTS).getOrDefault(concept, "Otros");
    }

    /** Total per category, largest first. */
    static List<Map.Entry<String, BigDecimal>> byConcept(List<ReportItem> items, boolean bill) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (ReportItem item : items) {
            totals.merge(conceptTitle(item.concept(), bill), item.amount(), BigDecimal::add);
        }
        List<Map.Entry<String, BigDecimal>> rows = new ArrayList<>(totals.entrySet());
        rows.sort(Map.Entry.<String, BigDecimal>comparingByValue().reversed());
        return rows;
    }

    /** Incomes and bills per month, at most the last 12 months. */
    static List<MonthTotals> byMonth(ReportData data) {
        TreeMap<YearMonth, BigDecimal[]> months = new TreeMap<>();
        for (ReportItem i : data.incomes()) {
            months.computeIfAbsent(YearMonth.from(i.date()), k -> zeros())[0] =
                    months.get(YearMonth.from(i.date()))[0].add(i.amount());
        }
        for (ReportItem b : data.bills()) {
            months.computeIfAbsent(YearMonth.from(b.date()), k -> zeros())[1] =
                    months.get(YearMonth.from(b.date()))[1].add(b.amount());
        }
        List<YearMonth> keys = new ArrayList<>(months.keySet());
        keys = keys.subList(Math.max(0, keys.size() - 12), keys.size());
        boolean multiYear = keys.stream().map(YearMonth::getYear).distinct().count() > 1;
        List<MonthTotals> result = new ArrayList<>();
        for (YearMonth key : keys) {
            String label = SpanishDates.MONTHS.get(key.getMonthValue() - 1)
                    + (multiYear ? " " + String.valueOf(key.getYear()).substring(2) : "");
            BigDecimal[] values = months.get(key);
            result.add(new MonthTotals(label, values[0], values[1]));
        }
        return result;
    }

    record MonthTotals(String label, BigDecimal incomes, BigDecimal bills) {
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
    }

    static String plural(int n) {
        return n + " movimiento" + (n == 1 ? "" : "s");
    }

    static String shortMoney(double value) {
        if (Math.abs(value) >= 10000) {
            return String.format(java.util.Locale.US, "$%,.0fk", value / 1000);
        }
        if (Math.abs(value) >= 1000) {
            return String.format(java.util.Locale.US, "$%,.1fk", value / 1000);
        }
        return String.format(java.util.Locale.US, "$%,.0f", value);
    }

    static double niceStep(double maximum) {
        double raw = maximum / 4;
        for (double step : new double[]{100, 250, 500, 1000, 2500, 5000, 10000, 25000, 50000, 100000, 250000, 500000}) {
            if (raw <= step) {
                return step;
            }
        }
        return 1_000_000;
    }

    private static String percent(BigDecimal part, BigDecimal total, int decimals) {
        if (total.signum() == 0) {
            return "0";
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(total, decimals, RoundingMode.HALF_UP).toPlainString();
    }

    // ---------------------------------------------------------------- blocks

    private void cover(Document document, PdfWriter writer, ReportData data, ReportSummary summary)
            throws DocumentException {
        document.add(text("Hola, " + summary.name(), font(regular, 11, INK_500), 4));
        document.add(text("Tu reporte de " + summary.title().toLowerCase(), font(bold, 24, GREEN_900), 4));
        document.add(text(summary.period(), font(bold, 11, GREEN_700), 18));
        document.add(kpiCards(summary));
        document.add(spacer(24));

        if (summary.countBills() + summary.countIncomes() == 0) {
            document.add(text("No hay movimientos registrados en este periodo. Prueba con otro rango de fechas.",
                    font(regular, 10, INK_800), 0));
            return;
        }
        List<MonthTotals> months = byMonth(data);
        if (!months.isEmpty()) {
            String what = summary.includeBills() && summary.includeIncomes()
                    ? "Ingresos contra gastos" : summary.title();
            document.add(text(what + " por mes", font(bold, 15, GREEN_900), 8));
            document.add(monthlyChart(writer, months, summary.includeBills(), summary.includeIncomes()));
            document.add(spacer(18));
        }

        List<Phrase> highlights = new ArrayList<>();
        if (summary.includeBills() && !data.bills().isEmpty()) {
            Map.Entry<String, BigDecimal> top = byConcept(data.bills(), true).get(0);
            Phrase phrase = new Phrase();
            phrase.add(new Chunk("Tu mayor gasto fue ", font(regular, 10, INK_800)));
            phrase.add(new Chunk(top.getKey(), font(bold, 10, INK_800)));
            phrase.add(new Chunk(": " + Money.format(top.getValue()) + " (" + percent(top.getValue(),
                    summary.totalBills(), 0) + " % de tus gastos).", font(regular, 10, INK_800)));
            highlights.add(phrase);
        }
        if (summary.includeIncomes() && !data.incomes().isEmpty()) {
            Map.Entry<String, BigDecimal> top = byConcept(data.incomes(), false).get(0);
            Phrase phrase = new Phrase();
            phrase.add(new Chunk("Tu principal fuente de ingresos fue ", font(regular, 10, INK_800)));
            phrase.add(new Chunk(top.getKey(), font(bold, 10, INK_800)));
            phrase.add(new Chunk(": " + Money.format(top.getValue()) + ".", font(regular, 10, INK_800)));
            highlights.add(phrase);
        }
        if (!highlights.isEmpty()) {
            PdfPTable box = new PdfPTable(1);
            box.setWidthPercentage(100);
            box.setKeepTogether(true);
            PdfPCell header = cell(new Phrase("Lo más destacado", font(bold, 11, INK_800)), INK_50);
            header.setPaddingTop(12);
            box.addCell(header);
            for (int i = 0; i < highlights.size(); i++) {
                PdfPCell row = cell(highlights.get(i), INK_50);
                row.setPaddingTop(3);
                if (i == highlights.size() - 1) {
                    row.setPaddingBottom(12);
                }
                box.addCell(row);
            }
            document.add(box);
        }
    }

    private PdfPTable kpiCards(ReportSummary summary) throws DocumentException {
        record Card(String label, String value, Color color, Color background, String note) {
        }
        List<Card> cards = new ArrayList<>();
        if (summary.includeIncomes()) {
            cards.add(new Card("Ingresos", Money.format(summary.totalIncomes()), GREEN_700, GREEN_50,
                    plural(summary.countIncomes())));
        }
        if (summary.includeBills()) {
            cards.add(new Card("Gastos", Money.format(summary.totalBills()), RED_600, RED_50,
                    plural(summary.countBills())));
        }
        if (summary.includeIncomes() && summary.includeBills()) {
            boolean positive = summary.balance().signum() >= 0;
            BigDecimal rate = summary.savingsRate();
            String note = rate != null && positive ? "Ahorraste el " + rate.toPlainString() + " % de tus ingresos"
                    : !positive ? "Gastaste más de lo que ingresaste" : "Sin ingresos en el periodo";
            cards.add(new Card("Balance", Money.format(summary.balance()), positive ? GREEN_900 : RED_600,
                    positive ? GREEN_100 : RED_50, note));
        }
        // Card, gap, card, gap, card
        int columns = cards.size() * 2 - 1;
        float[] widths = new float[columns];
        for (int i = 0; i < columns; i++) {
            widths[i] = i % 2 == 0 ? 10f : 1f;
        }
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        for (int i = 0; i < cards.size(); i++) {
            if (i > 0) {
                PdfPCell gap = new PdfPCell();
                gap.setBorder(Rectangle.NO_BORDER);
                table.addCell(gap);
            }
            Card card = cards.get(i);
            Paragraph content = new Paragraph();
            content.add(new Paragraph(card.label().toUpperCase(), font(regular, 8.5f, INK_500)));
            Paragraph value = new Paragraph(card.value(), font(bold, 17, card.color()));
            value.setSpacingBefore(2);
            content.add(value);
            Paragraph note = new Paragraph(card.note(), font(regular, 8, INK_500));
            note.setSpacingBefore(2);
            content.add(note);
            PdfPCell cell = new PdfPCell();
            cell.addElement(content);
            cell.setBackgroundColor(card.background());
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPadding(12);
            cell.setPaddingTop(6);
            table.addCell(cell);
        }
        return table;
    }

    /** Grouped bar chart drawn as vector graphics. */
    private Image monthlyChart(PdfWriter writer, List<MonthTotals> months, boolean includeBills,
                               boolean includeIncomes) throws BadElementException {
        List<double[]> series = new ArrayList<>();
        List<Color> colors = new ArrayList<>();
        List<String> names = new ArrayList<>();
        if (includeIncomes) {
            series.add(months.stream().mapToDouble(m -> m.incomes().doubleValue()).toArray());
            colors.add(GREEN_500);
            names.add("Ingresos");
        }
        if (includeBills) {
            series.add(months.stream().mapToDouble(m -> m.bills().doubleValue()).toArray());
            colors.add(RED_600);
            names.add("Gastos");
        }
        float height = 190;
        PdfTemplate chart = writer.getDirectContent().createTemplate(CONTENT_W, height);
        float x0 = 46;
        float y0 = 28;
        float plotW = Math.min(CONTENT_W - 56, 70 + 60f * months.size() * series.size());
        float plotH = height - 58;
        double top = series.stream().flatMapToDouble(java.util.Arrays::stream).max().orElse(0);
        if (top <= 0) {
            top = 1;
        }
        double maxValue = top * 1.12;
        double step = niceStep(maxValue);

        // Grid and value labels
        chart.setLineWidth(0.4f);
        chart.setColorStroke(INK_200);
        for (double v = 0; v <= maxValue; v += step) {
            float y = y0 + (float) (v / maxValue * plotH);
            chart.moveTo(x0, y);
            chart.lineTo(x0 + plotW, y);
            chart.stroke();
            drawText(chart, regular, 7.5f, INK_500, shortMoney(v), x0 - 5, y - 2.5f, Element.ALIGN_RIGHT);
        }

        // Bars
        float groupW = plotW / months.size();
        float groupSpacing = months.size() <= 6 ? 10 : 5;
        float barSpacing = 2;
        float barW = (groupW - groupSpacing - barSpacing * (series.size() - 1)) / series.size();
        for (int m = 0; m < months.size(); m++) {
            float groupX = x0 + m * groupW + groupSpacing / 2;
            for (int s = 0; s < series.size(); s++) {
                float barH = (float) (series.get(s)[m] / maxValue * plotH);
                chart.setColorFill(colors.get(s));
                chart.rectangle(groupX + s * (barW + barSpacing), y0, barW, barH);
                chart.fill();
            }
            drawText(chart, regular, 8, INK_500, months.get(m).label(), x0 + m * groupW + groupW / 2, y0 - 12,
                    Element.ALIGN_CENTER);
        }
        chart.setColorStroke(INK_200);
        chart.moveTo(x0, y0);
        chart.lineTo(x0 + plotW, y0);
        chart.stroke();

        // Legend
        float legendX = x0;
        for (int s = 0; s < names.size(); s++) {
            chart.setColorFill(colors.get(s));
            chart.roundRectangle(legendX, height - 14, 9, 9, 2);
            chart.fill();
            drawText(chart, regular, 8, INK_800, names.get(s), legendX + 13, height - 12.5f, Element.ALIGN_LEFT);
            legendX += 70;
        }
        return Image.getInstance(chart);
    }

    /** One horizontal bar per category with its amount and share of the total. */
    private Image categoryBars(PdfWriter writer, List<Map.Entry<String, BigDecimal>> rows, Color color)
            throws BadElementException {
        BigDecimal total = rows.stream().map(Map.Entry::getValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        double top = rows.isEmpty() ? 1 : rows.get(0).getValue().doubleValue();
        if (top <= 0) {
            top = 1;
        }
        float rowH = 21;
        float labelW = 128;
        float valueW = 112;
        float barW = CONTENT_W - labelW - valueW - 10;
        PdfTemplate bars = writer.getDirectContent().createTemplate(CONTENT_W, rowH * rows.size());
        for (int i = 0; i < rows.size(); i++) {
            Map.Entry<String, BigDecimal> row = rows.get(i);
            float y = rowH * (rows.size() - 1 - i);
            drawText(bars, regular, 8.5f, INK_800, row.getKey(), 0, y + 7, Element.ALIGN_LEFT);
            bars.setColorFill(INK_50);
            bars.roundRectangle(labelW, y + 4, barW, 11, 3);
            bars.fill();
            bars.setColorFill(color);
            bars.roundRectangle(labelW, y + 4, Math.max((float) (barW * row.getValue().doubleValue() / top), 3), 11, 3);
            bars.fill();
            drawText(bars, regular, 8.5f, INK_800,
                    Money.format(row.getValue()) + "  ·  " + percent(row.getValue(), total, 1) + " %",
                    CONTENT_W, y + 7, Element.ALIGN_RIGHT);
        }
        return Image.getInstance(bars);
    }

    private PdfPTable movementsTable(List<ReportItem> items, boolean bill, BigDecimal total) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.95f, 3.4f, 1.65f, 1.4f});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        Font th = font(bold, 8.5f, Color.WHITE);
        for (String title : List.of("Fecha", "Movimiento", "Categoría", "Monto")) {
            PdfPCell cell = cell(new Phrase(title, th), GREEN_700);
            if ("Monto".equals(title)) {
                cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            }
            table.addCell(cell);
        }
        List<ReportItem> sorted = items.stream()
                .sorted(Comparator.comparing(ReportItem::date).thenComparing(ReportItem::title))
                .toList();
        Font text = font(regular, 8.5f, INK_800);
        Font muted = font(regular, 8.5f, INK_500);
        for (int i = 0; i < sorted.size(); i++) {
            ReportItem item = sorted.get(i);
            Color background = i % 2 == 1 ? INK_50 : null;
            table.addCell(row(new Phrase(SpanishDates.format(item.date()), muted), background, Element.ALIGN_LEFT));
            table.addCell(row(new Phrase(item.title(), text), background, Element.ALIGN_LEFT));
            table.addCell(row(new Phrase(conceptTitle(item.concept(), bill), muted), background, Element.ALIGN_LEFT));
            table.addCell(row(new Phrase(Money.format(item.amount()), text), background, Element.ALIGN_RIGHT));
        }
        Font totalFont = font(bold, 8.5f, INK_800);
        Color accent = bill ? RED_600 : GREEN_700;
        PdfPCell[] totalRow = {
                cell(new Phrase(""), GREEN_50),
                cell(new Phrase("Total (" + plural(items.size()) + ")", totalFont), GREEN_50),
                cell(new Phrase(""), GREEN_50),
                cell(new Phrase(Money.format(total), totalFont), GREEN_50)
        };
        totalRow[3].setHorizontalAlignment(Element.ALIGN_RIGHT);
        for (PdfPCell cell : totalRow) {
            cell.setBorder(Rectangle.TOP);
            cell.setBorderColor(accent);
            cell.setBorderWidth(1);
            table.addCell(cell);
        }
        return table;
    }

    private void section(Document document, PdfWriter writer, String title, List<ReportItem> items, boolean bill)
            throws DocumentException {
        String noun = bill ? "gastos" : "ingresos";
        document.add(text(title, font(bold, 24, GREEN_900), 4));
        if (items.isEmpty()) {
            document.add(spacer(8));
            document.add(text("No hay " + noun + " registrados en este periodo.", font(regular, 10, INK_800), 0));
            return;
        }
        BigDecimal total = ReportSummary.sum(items);
        document.add(text(Money.format(total) + " en " + plural(items.size()), font(bold, 11, GREEN_700), 16));
        document.add(text("Por categoría", font(bold, 15, GREEN_900), 0));
        document.add(text("Cuánto representa cada categoría del total de " + noun + ".",
                font(regular, 9, INK_500), 10));
        document.add(categoryBars(writer, byConcept(items, bill), bill ? RED_600 : GREEN_500));
        document.add(spacer(20));
        document.add(text("Detalle de movimientos", font(bold, 15, GREEN_900), 8));
        document.add(movementsTable(items, bill, total));
    }

    // ---------------------------------------------------------------- helpers

    private static Font font(BaseFont base, float size, Color color) {
        return new Font(base, size, Font.NORMAL, color);
    }

    private static Paragraph text(String content, Font font, float spacingAfter) {
        Paragraph paragraph = new Paragraph(content, font);
        paragraph.setLeading(font.getSize() * 1.25f);
        paragraph.setSpacingAfter(spacingAfter);
        return paragraph;
    }

    private static Paragraph spacer(float height) {
        Paragraph paragraph = new Paragraph(" ");
        paragraph.setLeading(height);
        return paragraph;
    }

    private static PdfPCell cell(Phrase phrase, Color background) {
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(Rectangle.NO_BORDER);
        if (background != null) {
            cell.setBackgroundColor(background);
        }
        cell.setPaddingLeft(14);
        cell.setPaddingRight(14);
        cell.setPaddingTop(5);
        cell.setPaddingBottom(5);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private static PdfPCell row(Phrase phrase, Color background, int alignment) {
        PdfPCell cell = cell(phrase, background);
        cell.setPaddingLeft(7);
        cell.setPaddingRight(7);
        cell.setHorizontalAlignment(alignment);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(INK_200);
        cell.setBorderWidth(0.4f);
        return cell;
    }

    private static void drawText(PdfContentByte canvas, BaseFont font, float size, Color color, String text,
                                 float x, float y, int alignment) {
        canvas.beginText();
        canvas.setFontAndSize(font, size);
        canvas.setColorFill(color);
        canvas.showTextAligned(alignment, text, x, y, 0);
        canvas.endText();
    }

    private static byte[] loadLogo() {
        try (InputStream in = new ClassPathResource("mail/logo.png").getInputStream()) {
            return in.readAllBytes();
        } catch (IOException missing) {
            return null;
        }
    }

    /** Header (logo, report name and period) and footer ("Página X de Y") on every page. */
    private final class PageFrame extends PdfPageEventHelper {

        private final ReportSummary summary;
        private PdfTemplate totalPages;

        private PageFrame(ReportSummary summary) {
            this.summary = summary;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            totalPages = writer.getDirectContent().createTemplate(40, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            float pageW = document.getPageSize().getWidth();
            float top = document.getPageSize().getHeight() - 40;
            if (logo != null) {
                try {
                    Image image = Image.getInstance(logo);
                    float h = 24;
                    image.scaleAbsolute(h * 751 / 332, h);
                    image.setAbsolutePosition(MARGIN, top - h + 6);
                    canvas.addImage(image);
                } catch (DocumentException | IOException ignored) {
                    // The report is still useful without the logo
                }
            }
            drawText(canvas, bold, 8.5f, GREEN_700, "Reporte de " + summary.title().toLowerCase(),
                    pageW - MARGIN, top - 2, Element.ALIGN_RIGHT);
            drawText(canvas, regular, 8, INK_500, summary.period(), pageW - MARGIN, top - 13, Element.ALIGN_RIGHT);
            canvas.setLineWidth(1);
            canvas.setColorStroke(GREEN_100);
            canvas.moveTo(MARGIN, top - 22);
            canvas.lineTo(pageW - MARGIN, top - 22);
            canvas.stroke();

            float footer = 0.62f * 72;
            canvas.setColorStroke(INK_200);
            canvas.moveTo(MARGIN, footer);
            canvas.lineTo(pageW - MARGIN, footer);
            canvas.stroke();
            drawText(canvas, regular, 7.5f, INK_500, "CleanCash · Generado el "
                            + SpanishDates.format(summary.generatedAt())
                            + " · Información privada: contiene tus datos financieros.",
                    MARGIN, 0.45f * 72, Element.ALIGN_LEFT);
            String page = "Página " + writer.getPageNumber() + " de ";
            float totalW = regular.getWidthPoint("99", 7.5f);
            drawText(canvas, regular, 7.5f, INK_500, page, pageW - MARGIN - totalW, 0.45f * 72,
                    Element.ALIGN_RIGHT);
            canvas.addTemplate(totalPages, pageW - MARGIN - totalW, 0.45f * 72);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            totalPages.beginText();
            totalPages.setFontAndSize(regular, 7.5f);
            totalPages.setColorFill(INK_500);
            totalPages.showText(String.valueOf(writer.getPageNumber() - 1));
            totalPages.endText();
        }
    }
}
