package com.juanvasco.cleancash.integration;

import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.entity.user.Recovery;
import com.juanvasco.cleancash.integration.mail.EmailNotificationService;
import com.juanvasco.cleancash.integration.mail.MailGateway;
import com.juanvasco.cleancash.integration.mail.MailMessage;
import com.juanvasco.cleancash.integration.mail.TemplateRenderer;
import com.juanvasco.cleancash.service.report.ReportData;
import com.juanvasco.cleancash.service.report.ReportItem;
import com.juanvasco.cleancash.service.report.ReportSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Email notifications")
class EmailNotificationServiceTest {

    private final List<MailMessage> sent = new ArrayList<>();
    private final MailGateway gateway = sent::add;
    private final EmailNotificationService service = new EmailNotificationService(gateway, new TemplateRenderer(),
            new AppProperties(ZoneId.of("America/Mexico_City"), "https://cleancash.app/",
                    new AppProperties.Security("0123456789abcdef0123456789abcdef", 1),
                    new AppProperties.Mail(false, "x@test"), new AppProperties.Recaptcha(false, "u", ""),
                    new AppProperties.Anthropic("", "m", "u", Duration.ofSeconds(1))));

    @Test
    @DisplayName("The reset email links to the frontend with the recovery id and token")
    void resetLink() {
        Recovery recovery = new Recovery(UUID.randomUUID(), "TOKEN123", Duration.ofMinutes(15), Instant.now());
        service.sendPasswordReset("ana@test.com", recovery);
        assertThat(sent).singleElement().satisfies(m -> {
            assertThat(m.subject()).isEqualTo("Recuperación de contraseña Clean Cash");
            assertThat(m.htmlBody()).contains("https://cleancash.app/reset/confirm/" + recovery.getId() + "/TOKEN123")
                    .doesNotContain("{{url}}");
        });
    }

    @Test
    @DisplayName("The report email escapes the name and shows the savings rate")
    void reportEmail() {
        ReportData data = new ReportData(List.of(new ReportItem("Renta", 2, new BigDecimal("6000"), LocalDate.of(2026, 6, 1))),
                List.of(new ReportItem("Nómina", 0, new BigDecimal("10000"), LocalDate.of(2026, 6, 1))));
        ReportSummary summary = ReportSummary.build(data, null, null, "Ana <b>López</b>", true, true,
                LocalDate.of(2026, 6, 15));
        service.sendReport("ana@test.com", new byte[]{1}, summary);

        MailMessage message = sent.get(0);
        assertThat(message.subject()).isEqualTo("Tu reporte de gastos e ingresos · Todo tu historial (1 jun 2026 – 1 jun 2026)");
        assertThat(message.htmlBody()).contains("Ana").doesNotContain("<b>López")
                .contains("Ahorraste el <b>40.0&nbsp;%</b>")
                .contains("$4,000.00")
                .doesNotContain("{{");
        assertThat(message.attachments()).singleElement()
                .satisfies(a -> assertThat(a.fileName()).isEqualTo("CleanCash_reporte_2026-06-15.pdf"));
    }
}
