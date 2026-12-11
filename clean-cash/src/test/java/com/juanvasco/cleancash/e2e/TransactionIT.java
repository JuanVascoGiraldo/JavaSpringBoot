package com.juanvasco.cleancash.e2e;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@DisplayName("E2E: bills and incomes")
class TransactionIT extends E2ETestBase {

    private String auth;

    @BeforeEach
    void session() {
        auth = newSession();
    }

    private String firstId(String route) {
        return as(auth).get(route).then().statusCode(200).extract().path("[0].id");
    }

    @Test
    @DisplayName("Unique, periodic and estimated bills get their subtype and flags")
    void registerAndList() {
        LocalDate start = today().minusMonths(2);
        as(auth).body(bill("Supermercado", 850.5, today())).post("/transactions/bills/").then().statusCode(200)
                .body("success", equalTo(true));
        as(auth).body(periodic("Renta", 9000, start, 2)).post("/transactions/bills").then().statusCode(200);
        Map<String, Object> estimated = periodic("Curso", 1200, start, 1);
        estimated.put("end_date", today().plusMonths(1).toString());
        estimated.put("description", "Curso de inglés");
        as(auth).body(estimated).post("/transactions/bills/").then().statusCode(200);

        as(auth).get("/transactions/bills/").then().statusCode(200)
                .body("", hasSize(3))
                .body("find { it.title == 'Supermercado' }.subtype", equalTo("unique"))
                .body("find { it.title == 'Supermercado' }.is_unique", equalTo(true))
                .body("find { it.title == 'Supermercado' }.period", nullValue())
                .body("find { it.title == 'Supermercado' }.can_be_updated", equalTo(false))
                .body("find { it.title == 'Renta' }.subtype", equalTo("periodic"))
                .body("find { it.title == 'Renta' }.period", equalTo(2))
                .body("find { it.title == 'Renta' }.can_be_finished", equalTo(true))
                .body("find { it.title == 'Curso' }.subtype", equalTo("estimated"))
                .body("find { it.title == 'Curso' }.description", equalTo("Curso de inglés"));
        as(auth).get("/transactions/incomes/").then().statusCode(200).body("", hasSize(0));
    }

    @Test
    @DisplayName("Business rules answer with the original error codes")
    void businessErrors() {
        Map<String, Object> noPeriod = bill("Sin periodo", 100, today());
        noPeriod.put("is_unique", false);
        as(auth).body(noPeriod).post("/transactions/bills/").then().statusCode(400).body("error_code", equalTo(2));

        Map<String, Object> badEnd = periodic("Fechas", 100, today(), 1);
        badEnd.put("end_date", today().minusDays(1).toString());
        as(auth).body(badEnd).post("/transactions/bills/").then().statusCode(400).body("error_code", equalTo(3));

        as(auth).body(bill("Cero", 0, today())).post("/transactions/bills/")
                .then().statusCode(400).body("error_code", equalTo(5));

        Map<String, Object> badConcept = bill("Concepto", 100, today());
        badConcept.put("concept", 9);
        as(auth).body(badConcept).post("/transactions/incomes/")
                .then().statusCode(400).body("error_code", equalTo(2))
                .body("message", equalTo("Concept for INCOME is not valid"));
    }

    @Test
    @DisplayName("Input validation answers 422 with the field location")
    void validation() {
        as(auth).body(bill("ab", 100, today())).post("/transactions/bills/")
                .then().statusCode(422).body("detail[0].loc", equalTo(List.of("body", "title")));
        as(auth).body(bill("Muy caro", 1_000_001, today())).post("/transactions/bills/")
                .then().statusCode(422).body("detail[0].loc", equalTo(List.of("body", "amount")));
        Map<String, Object> shortDescription = bill("Descripción", 100, today());
        shortDescription.put("description", "no");
        as(auth).body(shortDescription).post("/transactions/bills/").then().statusCode(422);
        as(auth).body("{not json").post("/transactions/bills/").then().statusCode(422);
    }

    @Test
    @DisplayName("Modify updates the fields; end before start is rejected")
    void modify() {
        as(auth).body(periodic("Netflix", 199, today().minusMonths(1), 2)).post("/transactions/bills/");
        String id = firstId("/transactions/bills/");

        Map<String, Object> change = new HashMap<>();
        change.put("transaction_id", id);
        change.put("title", "Netflix Premium");
        change.put("concept", 4);
        change.put("description", "Plan familiar");
        change.put("start_date", today().minusMonths(1).toString());
        change.put("amount", 299);
        as(auth).body(change).put("/transactions/bills/modify/").then().statusCode(200);
        as(auth).get("/transactions/bills").then()
                .body("[0].title", equalTo("Netflix Premium"))
                .body("[0].concept", equalTo(4))
                .body("[0].amount", equalTo(299.0f))
                .body("[0].period", equalTo(2));

        change.put("end_date", today().minusMonths(2).toString());
        as(auth).body(change).put("/transactions/bills/modify/").then().statusCode(400).body("error_code", equalTo(4));

        change.remove("end_date");
        change.put("concept", 99);
        as(auth).body(change).put("/transactions/bills/modify/").then().statusCode(400).body("error_code", equalTo(2));
    }

    @Test
    @DisplayName("Finish ends a periodic movement today and only once")
    void finish() {
        as(auth).body(periodic("Gimnasio", 500, today().minusMonths(3), 2)).post("/transactions/bills/");
        String id = firstId("/transactions/bills/");

        as(auth).put("/transactions/bills/finish/{id}/", id).then().statusCode(200);
        as(auth).get("/transactions/bills/").then()
                .body("[0].end_date", equalTo(today().toString()))
                .body("[0].can_be_updated", equalTo(false));
        as(auth).put("/transactions/bills/finish/{id}", id).then().statusCode(400).body("error_code", equalTo(4));
    }

    @Test
    @DisplayName("A bill cannot be changed through the income routes, nor by another user")
    void isolation() {
        as(auth).body(bill("Privado", 100, today())).post("/transactions/bills/");
        String id = firstId("/transactions/bills/");

        as(auth).post("/transactions/delete/incomes/{id}", id).then().statusCode(404).body("error_code", equalTo(1));
        String other = newSession();
        as(other).post("/transactions/delete/bills/{id}", id).then().statusCode(404);
        as(other).get("/transactions/bills/").then().body("", hasSize(0));

        as(auth).post("/transactions/delete/bills/{id}/", id).then().statusCode(200);
        as(auth).get("/transactions/bills/").then().body("", hasSize(0));
        as(auth).post("/transactions/delete/bills/{id}", id).then().statusCode(404);
        as(auth).post("/transactions/delete/bills/{id}", "not-a-uuid").then().statusCode(422);
    }
}
