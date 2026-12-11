package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

/**
 * The full story the frontend drives, step by step:
 * the admin sets up a team, the employee works a day, the supervisor reviews it
 * and the admin deactivates the employee.
 */
@DisplayName("E2E: complete user journey")
class UserJourneyIT extends E2ETestBase {

    @Test
    void adminEmployeeAndSupervisorFlow() {
        // 1. The admin logs in with the seeded account
        given().spec(api).body(Map.of("email", "juan@gmail.com", "employee_number", "EMP345"))
                .when().post("/users/login")
                .then().statusCode(200).body("user_id", equalTo(ADMIN_ID));

        // 2. The admin creates a supervisor and an employee assigned to them
        Map<String, Object> supervisorBody = newUser("Marta", 2, List.of(2, 4), null);
        String supervisor = createUser(supervisorBody);
        Map<String, Object> employeeBody = newUser("Nico", 1, List.of(2), supervisor);
        String employee = createUser(employeeBody);

        // 3. The employee logs in
        given().spec(api)
                .body(Map.of("email", employeeBody.get("email"), "employee_number", employeeBody.get("employee_number")))
                .when().post("/users/login")
                .then().statusCode(200).body("user_id", equalTo(employee));

        // 4. Checks in at 09:20 local (late) and sees it on their screen
        check(employee, 1, "2026-03-04T15:20:00Z").statusCode(200).body("success", equalTo(true));
        given().spec(api).header("TIMESTAMP", "2026-03-04T17:20:00Z")
                .when().get("/users/{id}", employee)
                .then().statusCode(200)
                .body("user.attendance_status", equalTo(3))
                .body("user.work_hours", equalTo("02:00:00"));

        // 5. Checks out at 17:50 local
        check(employee, 2, "2026-03-04T23:50:00Z").statusCode(200).body("success", equalTo(true));

        // 6. The supervisor logs in and reviews the day
        given().spec(api)
                .body(Map.of("email", supervisorBody.get("email"), "employee_number", supervisorBody.get("employee_number")))
                .when().post("/users/login")
                .then().statusCode(200).body("user_id", equalTo(supervisor));
        given().spec(api).header("TIMESTAMP", "2026-03-05T15:00:00Z").queryParam("date", "2026-03-04")
                .when().get("/users/by-supervisor/{id}", supervisor)
                .then().statusCode(200)
                .body("users.id", contains(employee))
                .body("users[0].attendance_status", equalTo(3))
                .body("users[0].work_hours", equalTo("08:30:00"));

        // 7. The admin deactivates the employee; the change is visible in the role list
        given().spec(api).body(Map.of("is_active", false))
                .when().put("/users/{id}", employee)
                .then().statusCode(200);
        given().spec(api).when().get("/users/by-role/1")
                .then().statusCode(200)
                .body("users.find { it.id == '%s' }.is_active".formatted(employee), equalTo(false));
    }
}
