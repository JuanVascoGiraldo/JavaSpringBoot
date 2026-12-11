package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

/**
 * Check-ins, check-outs and the tolerance rules, through the real API.
 * Times are sent in the TIMESTAMP header in UTC; Mexico City is UTC-6, so 09:00 local = 15:00Z.
 */
@DisplayName("E2E: attendance")
class AttendanceIT extends E2ETestBase {

    private static final int IN = 1;
    private static final int OUT = 2;

    private static final int COMPLETE = 1;
    private static final int OPEN = 2;
    private static final int LATE = 3;
    private static final int ABSENT = 4;

    private io.restassured.response.ValidatableResponse detailAt(String userId, String isoTimestamp) {
        return given().spec(api).header("TIMESTAMP", isoTimestamp)
                .when().get("/users/{id}", userId)
                .then().statusCode(200);
    }

    @Nested
    @DisplayName("Workday lifecycle")
    class Lifecycle {

        @Test
        void onTimeCheckInOpensTheWorkdayAndCountsHoursUntilNow() {
            String user = createEmployee("Ana", SUPERVISOR_UNO_ID);

            check(user, IN, "2026-03-02T14:55:00Z")              // 08:55 local
                    .statusCode(200)
                    .body("success", equalTo(true))
                    .body("user_id", equalTo(user))
                    .body("type", equalTo(IN))
                    .body("timestamp", equalTo("2026-03-02T14:55:00Z"));

            detailAt(user, "2026-03-02T18:00:00Z")               // 12:00 local
                    .body("user.attendance_status", equalTo(OPEN))
                    .body("user.work_hours", equalTo("03:05:00"));
        }

        @Test
        void checkOutClosesTheWorkdayAsComplete() {
            String user = createEmployee("Beto", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T15:00:00Z").statusCode(200);   // 09:00 local
            check(user, OUT, "2026-03-02T23:15:00Z").statusCode(200)   // 17:15 local
                    .body("success", equalTo(true)).body("type", equalTo(OUT));

            detailAt(user, "2026-03-02T23:59:00Z")
                    .body("user.attendance_status", equalTo(COMPLETE))
                    .body("user.work_hours", equalTo("08:15:00"));
        }

        @Test
        void checksOnAClosedWorkdayAreIgnored() {
            String user = createEmployee("Caro", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T15:00:00Z").statusCode(200);
            check(user, OUT, "2026-03-02T23:00:00Z").statusCode(200);

            check(user, OUT, "2026-03-02T23:30:00Z").statusCode(200).body("success", equalTo(false));
            check(user, IN, "2026-03-02T23:40:00Z").statusCode(200).body("success", equalTo(false));

            detailAt(user, "2026-03-02T23:59:00Z")
                    .body("user.attendance_status", equalTo(COMPLETE))
                    .body("user.work_hours", equalTo("08:00:00"));
            assertThat(countWorkdays(user)).isEqualTo(1);
        }

        @Test
        void repeatedCheckInKeepsTheFirstOne() {
            String user = createEmployee("Dani", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T15:00:00Z").statusCode(200);
            check(user, IN, "2026-03-02T17:00:00Z").statusCode(200).body("success", equalTo(true));

            detailAt(user, "2026-03-02T18:00:00Z")
                    .body("user.attendance_status", equalTo(OPEN))
                    .body("user.work_hours", equalTo("03:00:00"));
            assertThat(countWorkdays(user)).isEqualTo(1);
        }

        @Test
        void aNewDayStartsANewWorkday() {
            String user = createEmployee("Eva", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T15:00:00Z").statusCode(200);
            check(user, OUT, "2026-03-02T23:00:00Z").statusCode(200);

            check(user, IN, "2026-03-03T15:00:00Z").statusCode(200).body("success", equalTo(true));

            assertThat(countWorkdays(user)).isEqualTo(2);
            detailAt(user, "2026-03-03T16:00:00Z")
                    .body("user.attendance_status", equalTo(OPEN))
                    .body("user.work_hours", equalTo("01:00:00"));
        }
    }

    @Nested
    @DisplayName("Tolerance rules")
    class Tolerance {

        @ParameterizedTest(name = "check-in at {0} local -> status {1}")
        @CsvSource({
                "08:00:00, 2",
                "09:15:00, 2",
                "09:15:01, 3",
                "10:00:00, 3",
                "10:00:01, 4",
                "14:00:00, 4"
        })
        void statusDependsOnCheckInTime(String localTime, int expectedStatus) {
            String user = createEmployee("Tol", SUPERVISOR_UNO_ID);
            // Mexico City is UTC-6 all year round
            Instant utc = Instant.parse("2026-03-02T" + localTime + "Z").plus(Duration.ofHours(6));

            check(user, IN, utc.toString()).statusCode(200);

            detailAt(user, "2026-03-02T23:59:00Z").body("user.attendance_status", equalTo(expectedStatus));
        }

        @Test
        void absentWorkdayCountsZeroHoursEvenAfterCheckOut() {
            String user = createEmployee("Fer", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T16:30:00Z").statusCode(200);   // 10:30 local
            check(user, OUT, "2026-03-02T23:00:00Z").statusCode(200);

            detailAt(user, "2026-03-02T23:59:00Z")
                    .body("user.attendance_status", equalTo(ABSENT))
                    .body("user.work_hours", equalTo("00:00:00"));
        }

        @Test
        void workdayDateIsTheLocalDateNotTheUtcDate() {
            String user = createEmployee("Gabo", SUPERVISOR_UNO_ID);

            check(user, IN, "2026-03-03T05:30:00Z").statusCode(200);   // 2026-03-02 23:30 local

            assertThat(workdayDate(user)).isEqualTo("2026-03-02");
        }
    }

    @Nested
    @DisplayName("Errors")
    class Errors {

        @Test
        void checkOutWithoutCheckInIsRejected() {
            String user = createEmployee("Hugo", SUPERVISOR_UNO_ID);

            check(user, OUT, "2026-03-02T23:00:00Z").statusCode(400)
                    .body("name", equalTo("check_out_without_check_in"));
            assertThat(countWorkdays(user)).isZero();
        }

        @Test
        void checkOutBeforeCheckInIsRejected() {
            String user = createEmployee("Iris", SUPERVISOR_UNO_ID);
            check(user, IN, "2026-03-02T15:00:00Z").statusCode(200);

            check(user, OUT, "2026-03-02T14:00:00Z").statusCode(400)
                    .body("name", equalTo("check_out_before_check_in"));
            detailAt(user, "2026-03-02T16:00:00Z").body("user.attendance_status", equalTo(OPEN));
        }

        @Test
        void unknownUserCannotCheckIn() {
            check("00000000-0000-0000-0000-000000000000", IN, "2026-03-02T15:00:00Z")
                    .statusCode(404).body("name", equalTo("user_not_found"));
        }

        @Test
        void invalidCheckTypeIsAValidationError() {
            String user = createEmployee("Juan", SUPERVISOR_UNO_ID);
            check(user, 3, "2026-03-02T15:00:00Z").statusCode(422);
            given().spec(api).body(Map.of()).when().post("/users/{id}/check", user)
                    .then().statusCode(422).body("errors.field[0]", equalTo("type"));
        }

        @Test
        void invalidTimestampHeaderIsRejected() {
            String user = createEmployee("Karla", SUPERVISOR_UNO_ID);
            check(user, IN, "yesterday afternoon").statusCode(400).body("name", equalTo("invalid_timestamp"));
        }
    }

    @Test
    void withoutTimestampHeaderTheServerClockIsUsed() {
        String user = createEmployee("Leo", SUPERVISOR_UNO_ID);
        Instant before = Instant.now().minusSeconds(5);

        String stamp = given().spec(api).body(Map.of("type", IN))
                .when().post("/users/{id}/check", user)
                .then().statusCode(200).body("success", equalTo(true))
                .extract().path("timestamp");

        assertThat(Instant.parse(stamp)).isBetween(before, Instant.now().plusSeconds(5));
    }
}
