package com.juanvasco.cleancash.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

@DisplayName("E2E: sign-up, sessions and email verification")
class AuthIT extends E2ETestBase {

    @Test
    @DisplayName("Sign-up sends the verification email and the profile shows the user")
    void signUpAndProfile() {
        String email = register("Nueva.Persona@E2E.test");
        assertThat(mail.sentTo("nueva.persona@e2e.test")).hasSize(1);
        assertThat(mail.last("nueva.persona@e2e.test").orElseThrow().htmlBody())
                .contains(verificationCode(email));

        String jwt = login("nueva.persona@e2e.test", PASSWORD);
        as("JWT " + jwt).get("/users/")
                .then().statusCode(200)
                .body("name", equalTo("Ana María"))
                .body("last_name", equalTo("López"))
                .body("email_is_verified", equalTo(false));
    }

    @Test
    @DisplayName("Sign-up rejects duplicated emails and usernames with their error codes")
    void duplicates() {
        Map<String, Object> first = newUser("dup@e2e.test");
        given().spec(api).body(first).post("/users").then().statusCode(201);

        Map<String, Object> sameEmail = newUser("DUP@e2e.test");
        given().spec(api).body(sameEmail).post("/users/")
                .then().statusCode(400).body("error_code", equalTo(4));

        Map<String, Object> sameUsername = newUser("other@e2e.test");
        sameUsername.put("username", first.get("username"));
        given().spec(api).body(sameUsername).post("/users/")
                .then().statusCode(400).body("error_code", equalTo(5));
    }

    @Test
    @DisplayName("Sign-up validates names, username and password with their error codes")
    void signUpValidation() {
        Map<String, Object> badName = newUser("a@e2e.test");
        badName.put("name", "Ana123");
        given().spec(api).body(badName).post("/users/")
                .then().statusCode(400).body("error_code", equalTo(0))
                .body("message", equalTo("Attribute name is not valid"));

        Map<String, Object> weak = newUser("b@e2e.test");
        weak.put("password", "weakpass");
        weak.put("re_password", "weakpass");
        given().spec(api).body(weak).post("/users/").then().statusCode(400).body("error_code", equalTo(1));

        Map<String, Object> different = newUser("c@e2e.test");
        different.put("re_password", "Secret1234");
        given().spec(api).body(different).post("/users/").then().statusCode(400).body("error_code", equalTo(2));

        Map<String, Object> badEmail = newUser("not-an-email");
        given().spec(api).body(badEmail).post("/users/")
                .then().statusCode(422).body("detail.loc", hasItem(java.util.List.of("body", "email")));
    }

    @Test
    @DisplayName("Login errors: unknown email 404, wrong password 400")
    void loginErrors() {
        register("login@e2e.test");
        given().spec(api).body(Map.of("email", "nobody@e2e.test", "password", PASSWORD)).post("/users/login")
                .then().statusCode(404).body("message", equalTo("User not found"));
        given().spec(api).body(Map.of("email", "login@e2e.test", "password", "Wrong1234")).post("/users/login")
                .then().statusCode(400).body("error_code", equalTo(2));
    }

    @Test
    @DisplayName("Protected routes need a valid session; JWT and Bearer schemes both work")
    void sessionRequired() {
        String jwt = login(register("session@e2e.test"), PASSWORD);
        given().spec(api).get("/users/")
                .then().statusCode(401).body("error_code", equalTo(401)).body("message", equalTo("Invalid session"));
        as("JWT not-a-token").get("/users/").then().statusCode(401);
        as("Bearer " + jwt).get("/users").then().statusCode(200);
        as("JWT " + jwt).get("/users/").then().statusCode(200);
    }

    @Test
    @DisplayName("A new login closes the previous session; logout closes the current one")
    void singleActiveSession() {
        String email = register("single@e2e.test");
        String first = login(email, PASSWORD);
        String second = login(email, PASSWORD);

        as("JWT " + first).get("/users/").then().statusCode(401);
        as("JWT " + second).get("/users/").then().statusCode(200);

        given().spec(api).body(Map.of("token", second)).post("/users/sessions/validate")
                .then().statusCode(200).body("valid", equalTo(true)).body("user_id", notNullValue());

        as("JWT " + second).post("/users/logout").then().statusCode(200);
        as("JWT " + second).get("/users/").then().statusCode(401);
        given().spec(api).body(Map.of("token", second)).post("/users/sessions/validate")
                .then().statusCode(200)
                .body("valid", equalTo(false))
                .body("user_id", equalTo("00000000-0000-0000-0000-000000000000"));
    }

    @Test
    @DisplayName("Email verification: resend keeps the code, the right code verifies the email")
    void emailVerification() {
        String email = register("verify@e2e.test");
        String auth = "JWT " + login(email, PASSWORD);
        String code = verificationCode(email);

        as(auth).post("/users/email/verify").then().statusCode(200).body("valid_until", notNullValue());
        assertThat(verificationCode(email)).isEqualTo(code);
        assertThat(mail.sentTo(email)).hasSize(2);

        as(auth).body(Map.of("value", "000000".equals(code) ? "111111" : "000000"))
                .post("/users/email/verify/validate").then().statusCode(200).body("valid", equalTo(false));
        as(auth).body(Map.of("value", code)).post("/users/email/verify/validate")
                .then().statusCode(200).body("valid", equalTo(true));

        as(auth).get("/users/").then().body("email_is_verified", equalTo(true));
        as(auth).post("/users/email/verify").then().statusCode(400).body("error_code", equalTo(1));
    }

    @Test
    @DisplayName("Three wrong codes expire the verification; a new one can be requested")
    void verificationAttempts() {
        String email = register("attempts@e2e.test");
        String auth = "JWT " + login(email, PASSWORD);
        String code = verificationCode(email);
        String wrong = code.equals("123456") ? "654321" : "123456";

        for (int i = 0; i < 3; i++) {
            as(auth).body(Map.of("value", wrong)).post("/users/email/verify/validate")
                    .then().statusCode(200).body("valid", equalTo(false));
        }
        as(auth).body(Map.of("value", code)).post("/users/email/verify/validate")
                .then().statusCode(401).body("error_code", equalTo(1));

        as(auth).post("/users/email/verify").then().statusCode(200);
        as(auth).body(Map.of("value", verificationCode(email))).post("/users/email/verify/validate")
                .then().statusCode(200).body("valid", equalTo(true));
    }

    @Test
    @DisplayName("Password recovery: the link works once and closes the open sessions")
    void passwordRecovery() {
        String email = register("reset@e2e.test");
        String oldSession = login(email, PASSWORD);

        given().spec(api).body(Map.of("email", "unknown@e2e.test")).post("/users/password/reset")
                .then().statusCode(404);
        given().spec(api).body(Map.of("email", email)).post("/users/password/reset")
                .then().statusCode(200).body("valid_until", notNullValue());
        assertThat(mail.last(email).orElseThrow().htmlBody()).contains("http://frontend.test/reset/confirm/");
        String[] link = resetLink(email);

        Map<String, Object> confirm = Map.of("recover_id", link[0], "recover_token", link[1],
                "password", "NewSecret1", "re_password", "NewSecret1");
        given().spec(api).body(Map.of("recover_id", link[0], "recover_token", "x".repeat(32),
                        "password", "NewSecret1", "re_password", "NewSecret1"))
                .put("/users/password/reset/confirm").then().statusCode(400).body("error_code", equalTo(2));
        given().spec(api).body(confirm).put("/users/password/reset/confirm")
                .then().statusCode(200).body("succes", equalTo(true));
        // The link works only once
        given().spec(api).body(confirm).put("/users/password/reset/confirm")
                .then().statusCode(400).body("error_code", equalTo(2));

        as("JWT " + oldSession).get("/users/").then().statusCode(401);
        given().spec(api).body(Map.of("email", email, "password", PASSWORD)).post("/users/login")
                .then().statusCode(400);
        login(email, "NewSecret1");
        assertThat(mail.last(email).orElseThrow().subject()).isEqualTo("Contraseña actualizada Clean Cash");
    }

    @Test
    @DisplayName("Changing the password requires a session and logs the user out")
    void changePassword() {
        String email = register("change@e2e.test");
        String auth = "JWT " + login(email, PASSWORD);
        as(auth).body(Map.of("password", "Another123", "re_password", "Another12"))
                .put("/users/password").then().statusCode(400).body("error_code", equalTo(2));
        as(auth).body(Map.of("password", "Another123", "re_password", "Another123"))
                .put("/users/password").then().statusCode(200).body("succes", equalTo(true));
        as(auth).get("/users/").then().statusCode(401);
        login(email, "Another123");
    }

    @Test
    @DisplayName("Health check and OpenAPI docs are public")
    void publicEndpoints() {
        given().spec(api).get("/health").then().statusCode(200);
        given().spec(api).get("/health/").then().statusCode(200);
        given().baseUri("http://localhost").port(port).get("/openapi.json")
                .then().statusCode(200).body("paths.keySet()", hasItem("/api/transactions/{kind}"))
                .body("info.title", equalTo("CleanCash API"));
        given().spec(api).get("/unknown/route").then().statusCode(401);
        given().spec(api).header("Authorization", newSession()).get("/unknown/route").then().statusCode(404);
        Map<String, Object> paths = given().baseUri("http://localhost").port(port).get("/openapi.json")
                .then().extract().jsonPath().getMap("paths");
        assertThat(paths.keySet()).allMatch(path -> path.startsWith("/api/"));
        given().baseUri("http://localhost").port(port).get("/openapi.json").then().body("tags.name", everyItem(notNullValue()));
    }
}
