package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/** Simultaneous requests must never create duplicated workdays or users. */
@DisplayName("E2E: concurrency")
class ConcurrencyIT extends E2ETestBase {

    private static final int REQUESTS = 10;

    /** Fires the same request from several threads at once and returns the HTTP status codes. */
    private List<Integer> fireConcurrently(Callable<Integer> request) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get());
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void simultaneousCheckInsCreateASingleWorkday() throws Exception {
        String user = createEmployee("Rafa", SUPERVISOR_UNO_ID);

        List<Integer> codes = fireConcurrently(() -> given().spec(api)
                .header("TIMESTAMP", "2026-03-02T15:00:00Z")
                .body(Map.of("type", 1))
                .post("/users/{id}/check", user)
                .statusCode());

        assertThat(codes).contains(200).allMatch(code -> code == 200 || code == 409);
        assertThat(countWorkdays(user)).isEqualTo(1);
    }

    @Test
    void simultaneousRegistrationsWithTheSameEmailCreateASingleUser() throws Exception {
        Map<String, Object> body = newUser("Sara", 1, List.of(1), null);

        List<Integer> codes = fireConcurrently(() -> {
            Map<String, Object> copy = new java.util.HashMap<>(body);
            copy.put("employee_number", "E2E-" + unique());   // only the email collides
            return given().spec(api).body(copy).post("/users/").statusCode();
        });

        assertThat(codes).containsOnlyOnce(200).allMatch(code -> code == 200 || code == 400 || code == 409);
        given().spec(api).body(Map.of("email", body.get("email"), "employee_number", "x"))
                .post("/users/login").then().statusCode(401);   // the user exists exactly once
    }
}
