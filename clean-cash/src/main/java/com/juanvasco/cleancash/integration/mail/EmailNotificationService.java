package com.juanvasco.cleancash.integration.mail;

import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.entity.user.Recovery;
import com.juanvasco.cleancash.entity.user.Verification;
import com.juanvasco.cleancash.service.report.ReportSummary;
import com.juanvasco.cleancash.util.Money;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the CleanCash emails (same templates, subjects and texts as the Python version). */
@Service
public class EmailNotificationService {

    private final MailGateway gateway;
    private final TemplateRenderer renderer;
    private final AppProperties properties;

    public EmailNotificationService(MailGateway gateway, TemplateRenderer renderer, AppProperties properties) {
        this.gateway = gateway;
        this.renderer = renderer;
        this.properties = properties;
    }

    public void sendVerification(String email, Verification verification) {
        String body = renderer.render("confirm.html", Map.of("numero", verification.getCode()));
        gateway.send(new MailMessage(email, "Verificación de correo electrónico Clean Cash", body, List.of()));
    }

    public void sendPasswordReset(String email, Recovery recovery) {
        String url = frontend() + "/reset/confirm/" + recovery.getId() + "/" + recovery.getToken();
        String body = renderer.render("recuperarpassword.html", Map.of("url", url, "correo", email));
        gateway.send(new MailMessage(email, "Recuperación de contraseña Clean Cash", body, List.of()));
    }

    public void sendPasswordUpdated(String email) {
        String body = renderer.render("password_updated.html", Map.of());
        gateway.send(new MailMessage(email, "Contraseña actualizada Clean Cash", body, List.of()));
    }

    public void sendReport(String email, byte[] pdf, ReportSummary summary) {
        String body = renderer.render("report.html", reportValues(summary));
        String subject = "Tu reporte de " + summary.title().toLowerCase(Locale.ROOT) + " · " + summary.period();
        String fileName = "CleanCash_reporte_" + summary.generatedAt() + ".pdf";
        gateway.send(new MailMessage(email, subject, body, List.of(new MailMessage.Attachment(fileName, pdf))));
    }

    /** Values for report.html; the indicators are table cells (HTML that works in email clients). */
    Map<String, String> reportValues(ReportSummary summary) {
        List<String> cells = new ArrayList<>();
        if (summary.includeIncomes()) {
            cells.add(cell("Ingresos", Money.format(summary.totalIncomes()), "#2F7A4F", "#EEF9F2"));
        }
        if (summary.includeBills()) {
            cells.add(cell("Gastos", Money.format(summary.totalBills()), "#C0392B", "#FDECEA"));
        }
        boolean both = summary.includeIncomes() && summary.includeBills();
        if (both) {
            boolean positive = summary.balance().signum() >= 0;
            cells.add(cell("Balance", Money.format(summary.balance()), positive ? "#13302A" : "#C0392B",
                    positive ? "#D6F0DF" : "#FDECEA"));
        }
        String highlight;
        if (summary.savingsRate() != null && summary.balance().signum() >= 0) {
            highlight = "Ahorraste el <b>" + summary.savingsRate().toPlainString()
                    + "&nbsp;%</b> de tus ingresos en este periodo. ¡Bien hecho!";
        } else if (both && summary.balance().signum() < 0) {
            highlight = "En este periodo gastaste más de lo que ingresaste. "
                    + "Revisa en el PDF en qué categorías se fue más dinero.";
        } else {
            highlight = "En el PDF adjunto encontrarás el detalle por categoría y cada uno de tus movimientos.";
        }
        String firstName = summary.name() == null ? "" : summary.name().split(" ")[0];
        return Map.of(
                "name", HtmlUtils.htmlEscape(firstName),
                "title", HtmlUtils.htmlEscape("Tu reporte de " + summary.title().toLowerCase(Locale.ROOT)),
                "period", HtmlUtils.htmlEscape(summary.period()),
                "kpis", String.join("", cells),
                "highlight", highlight,
                "url", frontend() + "/user/reports",
                "privacy", frontend() + "/aviso-de-privacidad",
                "year", String.valueOf(summary.generatedAt() != null ? summary.generatedAt().getYear()
                        : LocalDate.now().getYear()));
    }

    private static String cell(String label, String value, String color, String background) {
        return "<td style=\"padding:0 5px;\" width=\"33%\" valign=\"top\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"background:" + background + ";border-radius:10px;\"><tr><td style=\"padding:14px 14px 12px;\">"
                + "<div style=\"font-size:11px;letter-spacing:.06em;text-transform:uppercase;color:#64776F;\">"
                + label + "</div>"
                + "<div style=\"font-size:18px;font-weight:bold;color:" + color
                + ";margin-top:4px;white-space:nowrap;\">" + value + "</div>"
                + "</td></tr></table></td>";
    }

    private String frontend() {
        String url = properties.frontendUrl();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
