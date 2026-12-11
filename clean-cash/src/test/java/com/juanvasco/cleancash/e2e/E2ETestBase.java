package com.juanvasco.cleancash.e2e;

import com.juanvasco.cleancash.integration.mail.MailGateway;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.filter.log.LogDetail;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;

/**
 * Base class for end-to-end tests.
 *
 * <p>The whole application starts on a random port and every test talks to it over real HTTP,
 * like the React frontend does. The database is a real PostgreSQL migrated by Flyway:
 * <ul>
 *   <li>by default a throwaway container started with Testcontainers (requires Docker);</li>
 *   <li>or an existing database when E2E_JDBC_URL is set (plus E2E_DB_USER / E2E_DB_PASSWORD).
 *       Use a disposable database: tests delete all its data.</li>
 * </ul>
 * Emails go to an in-memory outbox and the Claude API is replaced by a local stub server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = {com.juanvasco.cleancash.CleanCashApplication.class, E2ETestBase.TestDoubles.class})
public abstract class E2ETestBase {

    protected static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    protected static final String PASSWORD = "Secret123";

    private static final String EXTERNAL_URL = System.getenv("E2E_JDBC_URL");
    private static final PostgreSQLContainer<?> POSTGRES;
    private static final Pattern RESET_LINK = Pattern.compile("/reset/confirm/([0-9a-f-]{36})/([A-Za-z0-9]{32})");

    static {
        if (EXTERNAL_URL == null || EXTERNAL_URL.isBlank()) {
            POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("clean_cash")
                    .withUsername("clean_cash")
                    .withPassword("clean_cash");
            POSTGRES.start();
        } else {
            POSTGRES = null;
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> EXTERNAL_URL);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("E2E_DB_USER", "clean_cash"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("E2E_DB_PASSWORD", "clean_cash"));
        }
        registry.add("app.anthropic.base-url", () -> AnthropicStub.get().baseUrl());
        registry.add("app.anthropic.api-key", () -> "test-key");
        registry.add("app.frontend-url", () -> "http://frontend.test");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestDoubles {

        @Bean
        @Primary
        RecordingMailGateway recordingMailGateway() {
            return new RecordingMailGateway();
        }
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected RecordingMailGateway mail;

    @Autowired
    private MailGateway activeGateway;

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
        jdbc.update("TRUNCATE goal_payments, goals, transactions, sessions, recoveries, verifications, "
                + "user_emails, users CASCADE");
        mail.clear();
        AnthropicStub.get().reset();
        if (activeGateway != mail) {
            throw new IllegalStateException("The recording mail gateway is not the active one");
        }
    }

    // ---------- helpers shared by the scenarios ----------

    protected static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected static LocalDate today() {
        return LocalDate.now(MEXICO);
    }

    protected Map<String, Object> newUser(String email) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Ana María");
        body.put("last_name", "López");
        body.put("username", "ana" + unique());
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("re_password", PASSWORD);
        body.put("birthdate", "1998-04-12");
        body.put("genre", 1);
        return body;
    }

    protected String register(String email) {
        given().spec(api).body(newUser(email))
                .when().post("/users/")
                .then().statusCode(201);
        return email;
    }

    protected String login(String email, String password) {
        return given().spec(api).body(Map.of("email", email, "password", password))
                .when().post("/users/login")
                .then().statusCode(200)
                .extract().path("jwt");
    }

    /** Registers a new user and returns the "Authorization" header value of a fresh session. */
    protected String newSession() {
        String email = "user." + unique() + "@e2e.test";
        register(email);
        return "JWT " + login(email, PASSWORD);
    }

    protected RequestSpecification as(String authorization) {
        return given().spec(api).header("Authorization", authorization);
    }

    protected String verificationCode(String email) {
        return jdbc.queryForObject("SELECT code FROM verifications WHERE value_id = ? ORDER BY created_at DESC LIMIT 1",
                String.class, email.toLowerCase());
    }

    /** Recovery id and token taken from the link of the last reset email. */
    protected String[] resetLink(String email) {
        String html = mail.last(email).orElseThrow().htmlBody();
        Matcher matcher = RESET_LINK.matcher(html);
        if (!matcher.find()) {
            throw new AssertionError("The email has no reset link");
        }
        return new String[]{matcher.group(1), matcher.group(2)};
    }

    protected static Map<String, Object> bill(String title, double amount, LocalDate start) {
        Map<String, Object> body = new HashMap<>();
        body.put("concept", 0);
        body.put("amount", amount);
        body.put("start_date", start.toString());
        body.put("title", title);
        body.put("is_unique", true);
        return body;
    }

    protected static Map<String, Object> periodic(String title, double amount, LocalDate start, int period) {
        Map<String, Object> body = bill(title, amount, start);
        body.put("is_unique", false);
        body.put("period", period);
        return body;
    }
}
