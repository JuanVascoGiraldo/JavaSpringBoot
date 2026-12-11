package com.juanvasco.cleancash.e2e;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;

@DisplayName("E2E: bank statement import with the Claude API (stubbed)")
class StatementIT extends E2ETestBase {

    private static final String TOOL_INPUT = """
            {"statement":{"bank":"BBVA Libretón","period_start":"2026-10-01","period_end":"2026-10-31",
                          "reported_charges":1250.5,"reported_credits":15000},
             "movements":[
               {"date":"2026-10-15","title":"Nómina","description":"SPEI RECIBIDO NOMINA ACME",
                "amount":15000,"type":"income","concept":0,"own_transfer":false},
               {"date":"2026-10-03","title":"Starbucks","description":"STARBUCKS   REFORMA",
                "amount":-150.5,"type":"bill","concept":0,"own_transfer":false},
               {"date":"2026-10-20","title":"Pago tarjeta","description":"PAGO TARJETA NU",
                "amount":1100,"type":"bill","concept":42,"own_transfer":true},
               {"date":"no-date","title":"Basura","description":"x","amount":10,"type":"bill","concept":0}
             ]}
            """;

    private String auth;
    private String pdf;

    @BeforeEach
    void session() {
        auth = newSession();
        pdf = Base64.getEncoder().encodeToString(("%PDF-1.4 statement " + unique()).getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    @DisplayName("Reading normalizes the movements, sorts them and checks the totals")
    void read() {
        AnthropicStub.get().respondWithTool(TOOL_INPUT);

        as(auth).body(Map.of("file", "data:application/pdf;base64," + pdf)).post("/transactions/statement/")
                .then().statusCode(200)
                .body("group_id", matchesPattern("^[0-9a-f]{64}$"))
                .body("movements", hasSize(3))
                .body("movements[0].title", equalTo("Starbucks"))
                .body("movements[0].amount", equalTo(150.5f))
                .body("movements[0].type", equalTo(0))
                .body("movements[1].type", equalTo(1))
                .body("movements[1].title", equalTo("Nómina"))
                .body("movements[2].concept", equalTo(11))
                .body("movements[2].own_transfer", equalTo(true))
                .body("movements[0].description", equalTo("STARBUCKS REFORMA"))
                .body("summary.bank", equalTo("BBVA Libretón"))
                .body("summary.detected_charges", equalTo(1250.5f))
                .body("summary.totals_match", equalTo(true))
                .body("already_imported", equalTo(0));

        String request = AnthropicStub.get().lastRequest();
        assertThat(request).contains("\"tool_choice\":{\"type\":\"tool\",\"name\":\"registrar_movimientos\"}")
                .contains("\"media_type\":\"application/pdf\"")
                .contains("x-api-key=test-key");
    }

    @Test
    @DisplayName("Import saves the movements; reading again marks them and importing again skips them")
    void importTwice() {
        AnthropicStub.get().respondWithTool(TOOL_INPUT);
        Map<String, Object> read = as(auth).body(Map.of("file", pdf)).post("/transactions/statement/")
                .then().statusCode(200).extract().as(Map.class);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> movements = (List<Map<String, Object>>) read.get("movements");
        List<Map<String, Object>> confirmed = new ArrayList<>();
        for (Map<String, Object> m : movements) {
            if (!Boolean.TRUE.equals(m.get("own_transfer"))) {
                Map<String, Object> item = new HashMap<>(m);
                item.remove("own_transfer");
                item.remove("already_imported");
                confirmed.add(item);
            }
        }
        Map<String, Object> body = Map.of("group_id", read.get("group_id"), "movements", confirmed);

        as(auth).body(body).post("/transactions/import/").then().statusCode(200)
                .body("imported", equalTo(2)).body("skipped", equalTo(0));
        as(auth).get("/transactions/bills/").then().body("", hasSize(1)).body("[0].subtype", equalTo("unique"));
        as(auth).get("/transactions/incomes/").then().body("", hasSize(1));

        as(auth).body(Map.of("file", pdf)).post("/transactions/statement/").then().statusCode(200)
                .body("already_imported", equalTo(2))
                .body("movements.find { it.title == 'Pago tarjeta' }.already_imported", equalTo(false));
        as(auth).body(body).post("/transactions/import/").then().statusCode(200)
                .body("imported", equalTo(0)).body("skipped", equalTo(2));
    }

    @Test
    @DisplayName("Files that are not PDFs or are too large are rejected before calling Claude")
    void invalidFiles() {
        String notPdf = Base64.getEncoder().encodeToString("hello".getBytes(StandardCharsets.US_ASCII));
        as(auth).body(Map.of("file", notPdf)).post("/transactions/statement/")
                .then().statusCode(400).body("error_code", equalTo(20));
        as(auth).body(Map.of("file", "%%%not base64%%%")).post("/transactions/statement/")
                .then().statusCode(400).body("error_code", equalTo(20));
        byte[] big = new byte[3 * 1024 * 1024 + 1];
        System.arraycopy("%PDF".getBytes(StandardCharsets.US_ASCII), 0, big, 0, 4);
        as(auth).body(Map.of("file", Base64.getEncoder().encodeToString(big))).post("/transactions/statement/")
                .then().statusCode(413).body("error_code", equalTo(21));
        assertThat(AnthropicStub.get().calls()).isZero();
    }

    @Test
    @DisplayName("Claude errors: a PDF problem is 400, an account problem is 503")
    void claudeErrors() {
        AnthropicStub.get().respondWithError(400, "The PDF specified is password protected");
        as(auth).body(Map.of("file", pdf)).post("/transactions/statement/")
                .then().statusCode(400).body("error_code", equalTo(20));

        AnthropicStub.get().respondWithError(400, "Your credit balance is too low");
        as(auth).body(Map.of("file", pdf)).post("/transactions/statement/")
                .then().statusCode(503).body("error_code", equalTo(22));

        AnthropicStub.get().respondWithError(529, "Overloaded");
        as(auth).body(Map.of("file", pdf)).post("/transactions/statement/").then().statusCode(503);
    }

    @Test
    @DisplayName("Import validation: concept per type, group id format and the 300 movements limit")
    void importValidation() {
        Map<String, Object> goalConcept = movement("bill", 99);
        as(auth).body(Map.of("movements", List.of(goalConcept))).post("/transactions/import/")
                .then().statusCode(422).body("detail[0].loc[1]", equalTo("movements[0].concept_valid"));
        as(auth).body(Map.of("group_id", "ABC", "movements", List.of(movement("bill", 0))))
                .post("/transactions/import/").then().statusCode(422);

        List<Map<String, Object>> many = new ArrayList<>();
        for (int i = 0; i < 301; i++) {
            many.add(movement("income", 7));
        }
        as(auth).body(Map.of("movements", many)).post("/transactions/import/")
                .then().statusCode(400).body("error_code", equalTo(23));
        as(auth).body(Map.of("movements", List.of())).post("/transactions/import/")
                .then().statusCode(200).body("imported", equalTo(0));
    }

    private static Map<String, Object> movement(String type, int concept) {
        Map<String, Object> m = new HashMap<>();
        m.put("date", today().toString());
        m.put("title", "Movimiento");
        m.put("description", "Descripción del banco");
        m.put("amount", 100);
        m.put("type", "bill".equals(type) ? 0 : 1);
        m.put("concept", concept);
        return m;
    }
}
