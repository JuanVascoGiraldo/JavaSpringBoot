package com.juanvasco.workattendance;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test: HTTP -> services -> JPA -> database (H2 + Flyway).
 * Walks through a workday: login, late check-in, check-out and the supervisor view.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkAttendanceFlowIntegrationTest {

    private static final String SUPERVISOR_DOS = "8f97ca9b-5309-4dae-9b6f-0f0732bbfc86";
    private static final String USER_TRES = "25923afd-d793-436a-b9be-61ff7e14574c";

    @Autowired
    private MockMvc mvc;

    @Test
    void fullWorkdayFlow() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());

        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"u3@gmail.com\", \"employee_number\": \"U003\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user_id").value(USER_TRES));

        // Check-in at 9:30 Mexico City time (15:30 UTC) -> late
        mvc.perform(post("/api/users/{id}/check", USER_TRES)
                        .header("TIMESTAMP", "2026-04-08T15:30:00Z")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Check-out at 17:30 Mexico City time
        mvc.perform(post("/api/users/{id}/check", USER_TRES)
                        .header("TIMESTAMP", "2026-04-08T23:30:00Z")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // A third check no longer changes the workday
        mvc.perform(post("/api/users/{id}/check", USER_TRES)
                        .header("TIMESTAMP", "2026-04-08T23:45:00Z")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));

        mvc.perform(get("/api/users/by-supervisor/{id}", SUPERVISOR_DOS).param("date", "2026-04-08")
                        .header("TIMESTAMP", "2026-04-09T15:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[0].employee_number").value("U003"))
                .andExpect(jsonPath("$.users[0].attendance_status").value(3))
                .andExpect(jsonPath("$.users[0].work_hours").value("08:00:00"));

        mvc.perform(get("/api/users/{id}", USER_TRES).header("TIMESTAMP", "2026-04-08T20:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("u3@gmail.com"))
                .andExpect(jsonPath("$.user.attendance_status").value(3))
                .andExpect(jsonPath("$.user.areas[0]").value(1));
    }

    @Test
    void checkOutWithoutCheckInReturnsDomainError() throws Exception {
        mvc.perform(post("/api/users/{id}/check", "06754e32-e7fb-4115-a015-1c51c3b0a170")
                        .header("TIMESTAMP", "2026-03-02T23:00:00Z")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": 2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").value("check_out_without_check_in"));
    }

    @Test
    void unknownUserReturns404() throws Exception {
        mvc.perform(get("/api/users/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.name").value("user_not_found"));
    }
}
