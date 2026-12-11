package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/** Employee management: create, read, partial update, list by role and login. */
@DisplayName("E2E: user management")
class UserManagementIT extends E2ETestBase {

    @Nested
    @DisplayName("Create")
    class Create {

        @Test
        void createdUserCanBeReadBack() {
            Map<String, Object> body = newUser("Ana", 1, List.of(5, 4), SUPERVISOR_UNO_ID);
            String id = createUser(body);

            given().spec(api)
                    .when().get("/users/{id}", id)
                    .then().statusCode(200)
                    .body("user.id", equalTo(id))
                    .body("user.first_name", equalTo("Ana"))
                    .body("user.email", equalTo(body.get("email")))
                    .body("user.employee_number", equalTo(body.get("employee_number")))
                    .body("user.role", equalTo(1))
                    .body("user.areas", contains(5, 4))
                    .body("user.is_active", equalTo(true))
                    .body("user.supervisor_id", equalTo(SUPERVISOR_UNO_ID))
                    .body("user.created_at", notNullValue())
                    .body("user.attendance_status", equalTo(4))
                    .body("user.work_hours", equalTo("00:00:00"));
        }

        @Test
        void emailIsStoredNormalizedAndDuplicatesAreCaseInsensitive() {
            Map<String, Object> first = newUser("Beto", 1, List.of(1), null);
            first.put("email", "Beto.Mixed@E2E.test");
            String id = createUser(first);

            given().spec(api).when().get("/users/{id}", id)
                    .then().body("user.email", equalTo("beto.mixed@e2e.test"));

            Map<String, Object> duplicate = newUser("Otro", 1, List.of(1), null);
            duplicate.put("email", "BETO.MIXED@e2e.test");
            given().spec(api).body(duplicate)
                    .when().post("/users/")
                    .then().statusCode(400).body("name", equalTo("email_already_exists"));
        }

        @Test
        void duplicatedEmployeeNumberIsRejected() {
            Map<String, Object> first = newUser("Caro", 1, List.of(1), null);
            createUser(first);

            Map<String, Object> duplicate = newUser("Dani", 1, List.of(1), null);
            duplicate.put("employee_number", first.get("employee_number"));
            given().spec(api).body(duplicate)
                    .when().post("/users/")
                    .then().statusCode(400).body("name", equalTo("employee_number_already_exists"));
        }

        @Test
        void invalidBodyReturnsEveryValidationError() {
            given().spec(api)
                    .body(Map.of("first_name", "", "last_name", "X", "email", "not-an-email",
                            "employee_number", "E1", "role", 1, "areas", List.of()))
                    .when().post("/users/")
                    .then().statusCode(422)
                    .body("name", equalTo("validation_error"))
                    .body("errors.field", hasItems("first_name", "email", "areas"));
        }

        @Test
        void unknownEnumValuesAndMalformedJsonAreRejected() {
            Map<String, Object> badRole = newUser("Eva", 9, List.of(1), null);
            given().spec(api).body(badRole).when().post("/users/")
                    .then().statusCode(422).body("name", equalTo("validation_error"));

            Map<String, Object> badArea = newUser("Eva", 1, List.of(42), null);
            given().spec(api).body(badArea).when().post("/users/")
                    .then().statusCode(422);

            given().spec(api).body("{\"first_name\": ").when().post("/users/")
                    .then().statusCode(422);
        }

        @Test
        void supervisorMustExistAndCannotBeARegularUser() {
            given().spec(api).body(newUser("Fer", 1, List.of(1), "00000000-0000-0000-0000-000000000000"))
                    .when().post("/users/")
                    .then().statusCode(400).body("name", equalTo("supervisor_not_found"));

            String regular = createEmployee("Gabo", null);
            given().spec(api).body(newUser("Hugo", 1, List.of(1), regular))
                    .when().post("/users/")
                    .then().statusCode(400).body("name", equalTo("supervisor_not_found"));
        }
    }

    @Nested
    @DisplayName("Update")
    class Update {

        @Test
        void partialUpdateChangesOnlyTheFieldsSent() {
            Map<String, Object> body = newUser("Iris", 1, List.of(1, 2), null);
            String id = createUser(body);

            given().spec(api)
                    .body(Map.of("first_name", "Iris María", "areas", List.of(3), "is_active", false,
                            "supervisor_id", SUPERVISOR_DOS_ID))
                    .when().put("/users/{id}", id)
                    .then().statusCode(200).body("success", equalTo(true)).body("user_id", equalTo(id));

            given().spec(api).when().get("/users/{id}", id)
                    .then().statusCode(200)
                    .body("user.first_name", equalTo("Iris María"))
                    .body("user.last_name", equalTo("E2E"))
                    .body("user.email", equalTo(body.get("email")))
                    .body("user.areas", contains(3))
                    .body("user.is_active", equalTo(false))
                    .body("user.supervisor_id", equalTo(SUPERVISOR_DOS_ID));
        }

        @Test
        void cannotTakeTheEmailOrNumberOfAnotherUser() {
            Map<String, Object> other = newUser("Juan", 1, List.of(1), null);
            createUser(other);
            String id = createEmployee("Karla", null);

            given().spec(api).body(Map.of("email", other.get("email")))
                    .when().put("/users/{id}", id)
                    .then().statusCode(400).body("name", equalTo("email_already_exists"));

            given().spec(api).body(Map.of("employee_number", other.get("employee_number")))
                    .when().put("/users/{id}", id)
                    .then().statusCode(400).body("name", equalTo("employee_number_already_exists"));
        }

        @Test
        void updatingAnUnknownUserReturns404() {
            given().spec(api).body(Map.of("first_name", "Nadie"))
                    .when().put("/users/{id}", "00000000-0000-0000-0000-000000000000")
                    .then().statusCode(404).body("name", equalTo("user_not_found"));
        }
    }

    @Nested
    @DisplayName("Queries")
    class Queries {

        @Test
        void listsUsersByRole() {
            String supervisor = createUser(newUser("Leo", 2, List.of(2), null));
            String employee = createEmployee("Mia", supervisor);

            given().spec(api).when().get("/users/by-role/2")
                    .then().statusCode(200)
                    .body("users.id", hasItems(supervisor, SUPERVISOR_UNO_ID, SUPERVISOR_DOS_ID))
                    .body("users.id", not(hasItem(employee)))
                    .body("users.find { it.id == '%s' }.full_name".formatted(supervisor), equalTo("Leo E2E"))
                    .body("users.find { it.id == '%s' }.supervisor_id".formatted(supervisor), nullValue());
        }

        @Test
        void invalidRoleOrIdInThePathIsRejected() {
            given().spec(api).when().get("/users/by-role/7").then().statusCode(422);
            given().spec(api).when().get("/users/not-a-uuid").then().statusCode(422);
        }

        @Test
        void unknownUserReturns404() {
            given().spec(api).when().get("/users/{id}", "00000000-0000-0000-0000-000000000000")
                    .then().statusCode(404).body("name", equalTo("user_not_found"));
        }
    }

    @Nested
    @DisplayName("Login")
    class Login {

        @Test
        void loginWithEmailAndEmployeeNumber() {
            Map<String, Object> body = newUser("Noe", 1, List.of(1), null);
            String id = createUser(body);

            given().spec(api)
                    .body(Map.of("email", ((String) body.get("email")).toUpperCase(),
                            "employee_number", body.get("employee_number")))
                    .when().post("/users/login")
                    .then().statusCode(200).body("success", equalTo(true)).body("user_id", equalTo(id));
        }

        @Test
        void wrongEmployeeNumberReturns401() {
            Map<String, Object> body = newUser("Olga", 1, List.of(1), null);
            createUser(body);

            given().spec(api).body(Map.of("email", body.get("email"), "employee_number", "WRONG"))
                    .when().post("/users/login")
                    .then().statusCode(401).body("name", equalTo("invalid_employee_number"));
        }

        @Test
        void unknownEmailReturns404() {
            given().spec(api).body(Map.of("email", "nobody@e2e.test", "employee_number", "X"))
                    .when().post("/users/login")
                    .then().statusCode(404).body("name", equalTo("user_not_found"));
        }

        @Test
        void newNumberWorksAfterAnUpdate() {
            Map<String, Object> body = newUser("Pau", 1, List.of(1), null);
            String id = createUser(body);
            String newNumber = "E2E-NEW-" + unique();
            given().spec(api).body(Map.of("employee_number", newNumber)).when().put("/users/{id}", id)
                    .then().statusCode(200);

            given().spec(api).body(Map.of("email", body.get("email"), "employee_number", body.get("employee_number")))
                    .when().post("/users/login").then().statusCode(401);
            given().spec(api).body(Map.of("email", body.get("email"), "employee_number", newNumber))
                    .when().post("/users/login").then().statusCode(200);
        }
    }
}
