package com.juanvasco.workattendance.e2e;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.filter.log.LogDetail;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;

/**
 * Base class for end-to-end tests.
 *
 * <p>The whole application starts on a random port and every test talks to it over real HTTP,
 * exactly like the React frontend does. The database is a real PostgreSQL migrated by Flyway:
 * <ul>
 *   <li>by default a throwaway container started with Testcontainers (requires Docker);</li>
 *   <li>or an existing database when E2E_JDBC_URL is set (plus E2E_DB_USER / E2E_DB_PASSWORD).
 *       Use a disposable database: tests delete the data they create.</li>
 * </ul>
 * The container is started once and shared by all E2E classes (singleton container pattern).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class E2ETestBase {

    /** Demo users inserted by the V2 Flyway migration. Tests never modify them. */
    protected static final String ADMIN_ID = "db2f9f14-2701-4111-998b-68b20cc237a6";
    protected static final String SUPERVISOR_UNO_ID = "7441c8e7-394b-4b0e-90c5-3210fdd8f957";
    protected static final String SUPERVISOR_DOS_ID = "8f97ca9b-5309-4dae-9b6f-0f0732bbfc86";
    private static final List<String> SEED_IDS = List.of(ADMIN_ID, SUPERVISOR_UNO_ID, SUPERVISOR_DOS_ID,
            "8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b", "06754e32-e7fb-4115-a015-1c51c3b0a170",
            "25923afd-d793-436a-b9be-61ff7e14574c");

    private static final String EXTERNAL_URL = System.getenv("E2E_JDBC_URL");
    private static final PostgreSQLContainer<?> POSTGRES;

    static {
        if (EXTERNAL_URL == null || EXTERNAL_URL.isBlank()) {
            POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("work_attendance")
                    .withUsername("work_attendance")
                    .withPassword("work_attendance");
            POSTGRES.start();
        } else {
            POSTGRES = null;
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> EXTERNAL_URL);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("E2E_DB_USER", "work_attendance"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("E2E_DB_PASSWORD", "work_attendance"));
        }
    }

    @LocalServerPort
    protected int port;

    @Autowired
    private JdbcTemplate jdbc;

    protected RequestSpecification api;

    @BeforeEach
    void prepare() {
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails(LogDetail.ALL);
        api = new RequestSpecBuilder()
                .setBaseUri("http://localhost")
                .setPort(port)
                .setBasePath("/api")
                .setContentType(ContentType.JSON)
                .build();
        cleanDatabase();
    }

    /** Leaves only the Flyway seed data, so every test starts from the same state. */
    private void cleanDatabase() {
        String seeds = String.join(",", SEED_IDS.stream().map(id -> "'" + id + "'").toList());
        jdbc.update("DELETE FROM work_attendances");
        jdbc.update("UPDATE users SET supervisor_id = NULL WHERE id NOT IN (" + seeds + ")");
        jdbc.update("DELETE FROM users WHERE id NOT IN (" + seeds + ")");
    }

    // ---------- helpers shared by the scenarios ----------

    /** Random suffix so employee numbers and emails never collide between tests. */
    protected static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected Map<String, Object> newUser(String firstName, int role, List<Integer> areas, String supervisorId) {
        String suffix = unique();
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("first_name", firstName);
        body.put("last_name", "E2E");
        body.put("email", firstName.toLowerCase() + "." + suffix + "@e2e.test");
        body.put("employee_number", "E2E-" + suffix);
        body.put("role", role);
        body.put("areas", areas);
        body.put("supervisor_id", supervisorId);
        return body;
    }

    /** Creates a user through the API and returns its id. */
    protected String createUser(Map<String, Object> body) {
        return given().spec(api).body(body)
                .when().post("/users/")
                .then().statusCode(200)
                .extract().path("user_id");
    }

    protected String createEmployee(String firstName, String supervisorId) {
        return createUser(newUser(firstName, 1, List.of(1), supervisorId));
    }

    /** Registers a check (1 = in, 2 = out) at a fixed instant, using the TIMESTAMP header. */
    protected io.restassured.response.ValidatableResponse check(String userId, int type, String isoTimestamp) {
        return given().spec(api)
                .header("TIMESTAMP", isoTimestamp)
                .body(Map.of("type", type))
                .when().post("/users/{id}/check", userId)
                .then();
    }

    /** Local workday date stored for a user (null when there is none). */
    protected String workdayDate(String userId) {
        return jdbc.query("SELECT attendance_date FROM work_attendances WHERE user_id = ?",
                rs -> rs.next() ? rs.getDate(1).toLocalDate().toString() : null, UUID.fromString(userId));
    }

    protected int countWorkdays(String userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM work_attendances WHERE user_id = ?", Integer.class, UUID.fromString(userId));
        return count == null ? 0 : count;
    }
}
