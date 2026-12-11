package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.equalTo;

/** A supervisor's daily view of their team, through the real API. */
@DisplayName("E2E: supervisor team view")
class SupervisorTeamIT extends E2ETestBase {

    private io.restassured.response.ValidatableResponse team(String supervisorId, String date, String now) {
        return given().spec(api).header("TIMESTAMP", now).queryParam("date", date)
                .when().get("/users/by-supervisor/{id}", supervisorId)
                .then();
    }

    @Test
    void showsOnlyTheirOwnTeamWithStatusAndHours() {
        String supervisor = createUser(newUser("Sofia", 2, List.of(1), null));
        String complete = createEmployee("Ana", supervisor);
        String open = createEmployee("Beto", supervisor);
        String late = createEmployee("Caro", supervisor);
        String absent = createEmployee("Dani", supervisor);
        String otherTeam = createEmployee("Abel", SUPERVISOR_DOS_ID);

        check(complete, 1, "2026-03-02T15:00:00Z").statusCode(200);   // 09:00 local
        check(complete, 2, "2026-03-02T23:30:00Z").statusCode(200);   // 17:30 local
        check(open, 1, "2026-03-02T14:45:00Z").statusCode(200);       // 08:45 local
        check(late, 1, "2026-03-02T15:40:00Z").statusCode(200);       // 09:40 local
        check(otherTeam, 1, "2026-03-02T15:00:00Z").statusCode(200);

        team(supervisor, "2026-03-02", "2026-03-02T19:00:00Z")        // 13:00 local
                .statusCode(200)
                .body("users.full_name", contains("Ana E2E", "Beto E2E", "Caro E2E", "Dani E2E"))
                .body("users.id", contains(complete, open, late, absent))
                .body("users.attendance_status", contains(1, 2, 3, 4))
                .body("users.work_hours", contains("08:30:00", "04:15:00", "03:20:00", "00:00:00"))
                .body("users[0].areas", contains(1))
                .body("users[0].employee_number", equalTo(
                        given().spec(api).get("/users/{id}", complete).path("user.employee_number")));
    }

    @Test
    void openWorkdaysFromPastDatesCountUntilTheOfficialCheckOut() {
        String supervisor = createUser(newUser("Tere", 2, List.of(1), null));
        String forgotToCheckOut = createEmployee("Ema", supervisor);
        check(forgotToCheckOut, 1, "2026-03-02T15:00:00Z").statusCode(200);

        team(supervisor, "2026-03-02", "2026-03-05T18:00:00Z")
                .statusCode(200)
                .body("users[0].attendance_status", equalTo(2))
                .body("users[0].work_hours", equalTo("08:00:00"));      // 09:00 -> 17:00
    }

    @Test
    void aDayWithoutChecksShowsEveryoneAbsent() {
        String supervisor = createUser(newUser("Ulises", 2, List.of(1), null));
        String member = createEmployee("Fito", supervisor);
        createEmployee("Gina", supervisor);
        check(member, 1, "2026-03-02T15:00:00Z").statusCode(200);

        team(supervisor, "2026-03-09", "2026-03-09T18:00:00Z")
                .statusCode(200)
                .body("users.attendance_status", everyItem(equalTo(4)))
                .body("users.work_hours", everyItem(equalTo("00:00:00")));
    }

    @Test
    void supervisorWithoutTeamGetsAnEmptyList() {
        String supervisor = createUser(newUser("Vale", 2, List.of(1), null));
        team(supervisor, "2026-03-02", "2026-03-02T18:00:00Z")
                .statusCode(200).body("users", empty());
    }

    @Test
    void dateIsRequiredAndMustBeIsoFormatted() {
        given().spec(api).when().get("/users/by-supervisor/{id}", SUPERVISOR_UNO_ID)
                .then().statusCode(422);
        given().spec(api).queryParam("date", "02/03/2026")
                .when().get("/users/by-supervisor/{id}", SUPERVISOR_UNO_ID)
                .then().statusCode(422);
    }
}
