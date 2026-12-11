package com.juanvasco.cleancash.e2e;

import com.juanvasco.cleancash.integration.mail.MailMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@DisplayName("E2E: reports")
class ReportIT extends E2ETestBase {

    @Test
    @DisplayName("Recurring movements are expanded and goals appear as bills and incomes")
    void getAll() {
        String email = "report." + unique() + "@e2e.test";
        register(email);
        String auth = "JWT " + login(email, PASSWORD);
        LocalDate start = today().minusWeeks(3);

        as(auth).body(bill("Café", 60, today())).post("/transactions/bills/");
        as(auth).body(periodic("Transporte", 200, start, 1)).post("/transactions/bills/");
        as(auth).body(Map.of("title", "Meta corta", "amount", 500, "start_date", today().minusDays(2).toString()))
                .post("/goals/");
        String goalId = as(auth).get("/goals/").then().extract().path("[0].id");
        as(auth).body(Map.of("id", goalId, "amount", 500)).post("/goals/payment/").then().statusCode(200);

        as(auth).get("/reports/").then().statusCode(200)
                // 1 unique + 4 weekly occurrences + 1 goal payment
                .body("bills", hasSize(6))
                .body("bills.findAll { it.title == 'Gasto periodico: \"Transporte\"' }", hasSize(4))
                .body("bills.find { it.concept == 99 }.title", equalTo("Abono a la meta \"Meta corta\""))
                .body("incomes", hasSize(1))
                .body("incomes[0].title", equalTo("Meta \"Meta corta\" alcanzada"))
                .body("incomes[0].amount", equalTo(500.0f));
    }

    @Test
    @DisplayName("Generating a report emails a PDF with the period in the subject")
    void generate() {
        String email = "pdf." + unique() + "@e2e.test";
        register(email);
        String auth = "JWT " + login(email, PASSWORD);
        as(auth).body(bill("Supermercado", 1500, today())).post("/transactions/bills/");
        Map<String, Object> salary = bill("Nómina", 20000, today());
        salary.put("concept", 0);
        as(auth).body(salary).post("/transactions/incomes/");
        mail.clear();

        as(auth).body(Map.of("type_report", 0)).post("/reports/").then().statusCode(200).body("success", equalTo(true));
        MailMessage message = mail.last(email).orElseThrow();
        assertThat(message.subject()).startsWith("Tu reporte de gastos e ingresos · Todo tu historial");
        assertThat(message.htmlBody()).contains("Ana").contains("Ahorraste el <b>92.5&nbsp;%</b>");
        assertThat(message.attachments()).singleElement().satisfies(attachment -> {
            assertThat(attachment.fileName()).isEqualTo("CleanCash_reporte_" + today() + ".pdf");
            assertThat(new String(attachment.content(), 0, 5)).isEqualTo("%PDF-");
        });

        as(auth).body(Map.of("type_report", 1, "from_date", today().minusDays(7).toString())).post("/reports/")
                .then().statusCode(200);
        assertThat(mail.last(email).orElseThrow().subject()).startsWith("Tu reporte de gastos · Desde el ");
        as(auth).body(Map.of("type_report", 7)).post("/reports/").then().statusCode(422);
    }
}
