package com.juanvasco.cleancash.e2e;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@DisplayName("E2E: savings goals")
class GoalIT extends E2ETestBase {

    private String auth;

    @BeforeEach
    void session() {
        auth = newSession();
    }

    private Map<String, Object> goal(String title, double amount, Integer period, Integer payments, String start) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("amount", amount);
        body.put("start_date", start);
        if (period != null) {
            body.put("period", period);
        }
        if (payments != null) {
            body.put("amount_period", payments);
        }
        return body;
    }

    private String goalId() {
        return as(auth).get("/goals/").then().extract().path("[0].id");
    }

    private void pay(String id, double amount, int expectedStatus) {
        as(auth).body(Map.of("id", id, "amount", amount)).post("/goals/payment/").then().statusCode(expectedStatus);
    }

    @Test
    @DisplayName("A periodic goal tracks payments until it is completed")
    void periodicGoal() {
        as(auth).body(goal("Laptop", 1000, 2, 3, today().minusDays(10).toString())).post("/goals/")
                .then().statusCode(200);
        String id = goalId();
        as(auth).get("/goals/").then()
                .body("[0].type", equalTo(1))
                .body("[0].amount_to_pay", equalTo(3000.0f))
                .body("[0].status", equalTo(1));

        pay(id, 1000, 200);
        pay(id, 500, 200);
        as(auth).get("/goals").then()
                .body("[0].amount_paid", equalTo(1500.0f))
                .body("[0].amount_remaining", equalTo(1500.0f))
                .body("[0].percentage_completed", equalTo(50.0f))
                .body("[0].number_of_payments_completed", equalTo(2))
                .body("[0].payments", hasSize(2));

        pay(id, 1500, 200);
        as(auth).get("/goals/").then()
                .body("[0].is_completed", equalTo(true))
                .body("[0].status", equalTo(2))
                .body("[0].end_date", equalTo(today().toString()));
        as(auth).body(Map.of("id", id, "amount", 10)).post("/goals/payment/")
                .then().statusCode(400).body("error_code", equalTo(1));
    }

    @Test
    @DisplayName("A goal that has not started does not accept payments")
    void futureGoal() {
        as(auth).body(goal("Viaje", 5000, null, null, today().plusDays(5).toString())).post("/goals/");
        String id = goalId();
        as(auth).get("/goals/").then().body("[0].status", equalTo(0)).body("[0].type", equalTo(2));
        pay(id, 100, 400);
        as(auth).put("/goals/finish/{id}/", id).then().statusCode(400).body("error_code", equalTo(3));
    }

    @Test
    @DisplayName("Period and number of payments go together and a goal cannot be daily")
    void periodicRules() {
        String start = today().toString();
        as(auth).body(goal("Sin pagos", 100, 2, null, start)).post("/goals/")
                .then().statusCode(400).body("error_code", equalTo(2));
        as(auth).body(goal("Sin periodo", 100, null, 3, start)).post("/goals/").then().statusCode(400);
        as(auth).body(goal("Diaria", 100, 0, 3, start)).post("/goals/").then().statusCode(400);
        as(auth).body(goal("ab", 100, null, null, start)).post("/goals/").then().statusCode(422);
    }

    @Test
    @DisplayName("Deleting a payment updates the progress; unknown payment is 404")
    void deletePayment() {
        as(auth).body(goal("Fondo", 2000, null, null, today().minusDays(1).toString())).post("/goals/");
        String id = goalId();
        pay(id, 300, 200);
        String paymentId = as(auth).get("/goals/").then().extract().path("[0].payments[0].id");

        as(auth).post("/goals/delete/payment/{goal}/{payment}/", id, java.util.UUID.randomUUID())
                .then().statusCode(404).body("error_code", equalTo(404));
        as(auth).post("/goals/delete/payment/{goal}/{payment}/", id, paymentId).then().statusCode(200);
        as(auth).get("/goals/").then().body("[0].amount_paid", equalTo(0.0f)).body("[0].payments", hasSize(0));
    }

    @Test
    @DisplayName("Update, finish and delete a goal")
    void lifecycle() {
        as(auth).body(goal("Coche", 50000, null, null, today().minusDays(30).toString())).post("/goals/");
        String id = goalId();

        Map<String, Object> update = goal("Coche usado", 40000, null, null, null);
        update.remove("start_date");
        update.put("id", id);
        update.put("description", "Enganche");
        as(auth).body(update).put("/goals/").then().statusCode(200);
        as(auth).get("/goals/").then().body("[0].title", equalTo("Coche usado")).body("[0].amount", equalTo(40000.0f));

        as(auth).put("/goals/finish/{id}", id).then().statusCode(200);
        as(auth).put("/goals/finish/{id}", id).then().statusCode(400).body("error_code", equalTo(1));

        as(auth).post("/goals/delete/{id}/", id).then().statusCode(200);
        as(auth).get("/goals/").then().body("", hasSize(0));
        as(auth).post("/goals/delete/{id}", id).then().statusCode(404);
        as(newSession()).get("/goals/").then().body("", hasSize(0));
    }
}
