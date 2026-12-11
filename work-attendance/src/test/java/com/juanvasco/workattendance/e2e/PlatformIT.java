package com.juanvasco.workattendance.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;

/** Cross-cutting behaviour: health check, OpenAPI docs, CORS and unknown routes. */
@DisplayName("E2E: platform")
class PlatformIT extends E2ETestBase {

    @Test
    void healthCheckAnswersWithAnEmptyObject() {
        given().spec(api)
                .when().get("/health")
                .then().statusCode(200).body("$", anEmptyMap());
    }

    @Test
    void openApiDocumentListsTheUserEndpoints() {
        given().baseUri("http://localhost").port(port)
                .when().get("/v3/api-docs")
                .then().statusCode(200)
                .body("paths", hasKey("/api/users/{userId}/check"))
                .body("paths", hasKey("/api/users/by-supervisor/{supervisorId}"))
                .body("paths.'/api/users/login'.post.summary", equalTo("Log in with email and employee number"));
    }

    @Test
    void corsAllowsTheReactDevServer() {
        given().spec(api)
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .when().options("/users/login")
                .then().statusCode(200)
                .header("Access-Control-Allow-Origin", equalTo("http://localhost:5173"));
    }

    @Test
    void corsRejectsUnknownOrigins() {
        given().spec(api)
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "POST")
                .when().options("/users/login")
                .then().statusCode(403);
    }

    @Test
    void unknownRouteReturns404WithJsonBody() {
        given().spec(api)
                .when().get("/does-not-exist")
                .then().statusCode(404)
                .body("name", equalTo("http_error"))
                .body("message", notNullValue());
    }
}
