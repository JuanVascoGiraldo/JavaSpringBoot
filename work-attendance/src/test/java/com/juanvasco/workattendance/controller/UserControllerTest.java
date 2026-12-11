package com.juanvasco.workattendance.controller;

import com.juanvasco.workattendance.config.ApplicationConfig;
import com.juanvasco.workattendance.controller.attendance.AttendanceController;
import com.juanvasco.workattendance.controller.user.UserController;
import com.juanvasco.workattendance.dto.request.CheckRequest;
import com.juanvasco.workattendance.dto.response.CheckResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.dto.response.UsersByRoleResponse;
import com.juanvasco.workattendance.entity.attendance.CheckType;
import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.exception.EmailAlreadyExistsException;
import com.juanvasco.workattendance.security.SecurityConfig;
import com.juanvasco.workattendance.service.AttendanceService;
import com.juanvasco.workattendance.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web layer in isolation: JSON contract (snake_case, numeric enums) and error format. */
@WebMvcTest({UserController.class, AttendanceController.class})
@Import({SecurityConfig.class, ApplicationConfig.class})
class UserControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean private UserService userService;
    @MockitoBean private AttendanceService attendanceService;

    private static final String VALID_USER = """
            {"first_name": "Ana", "last_name": "López", "email": "ana@mail.com",
             "employee_number": "U100", "role": 1, "areas": [5, 4]}
            """;

    @Test
    void createsUserWithSnakeCaseBodyAndTrailingSlash() throws Exception {
        UUID id = UUID.randomUUID();
        when(userService.create(any())).thenReturn(new UserIdResponse(true, id));

        mvc.perform(post("/api/users/").contentType(MediaType.APPLICATION_JSON).content(VALID_USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.user_id").value(id.toString()));
    }

    @Test
    void invalidBodyReturnsValidationErrors() throws Exception {
        mvc.perform(post("/api/users/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"first_name": "", "last_name": "López", "email": "no-es-correo",
                                 "employee_number": "U100", "role": 1, "areas": []}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.name").value("validation_error"))
                .andExpect(jsonPath("$.errors[?(@.field == 'first_name')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'areas')]").exists());
    }

    @Test
    void unknownEnumValueIsAValidationError() throws Exception {
        mvc.perform(post("/api/users/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_USER.replace("\"role\": 1", "\"role\": 9")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.name").value("validation_error"));
    }

    @Test
    void businessErrorsKeepTheOriginalFormat() throws Exception {
        when(userService.create(any())).thenThrow(new EmailAlreadyExistsException("ana@mail.com"));

        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(VALID_USER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").value("email_already_exists"))
                .andExpect(jsonPath("$.message").value("The email 'ana@mail.com' is already registered."));
    }

    @Test
    void checkUsesTimestampHeader() throws Exception {
        UUID id = UUID.randomUUID();
        Instant timestamp = Instant.parse("2026-01-20T15:00:00Z");
        when(attendanceService.registerCheck(eq(id), eq(new CheckRequest(CheckType.IN)), eq(timestamp)))
                .thenReturn(new CheckResponse(true, id, 1, timestamp));

        mvc.perform(post("/api/users/{id}/check", id)
                        .header("TIMESTAMP", "2026-01-20T15:00:00+00:00")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.type").value(1))
                .andExpect(jsonPath("$.timestamp").value("2026-01-20T15:00:00Z"));
    }

    @Test
    void invalidTimestampHeaderIsRejected() throws Exception {
        mvc.perform(post("/api/users/{id}/check", UUID.randomUUID())
                        .header("TIMESTAMP", "ayer en la tarde")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").value("invalid_timestamp"));
    }

    @Test
    void getsUsersByNumericRole() throws Exception {
        UUID id = UUID.randomUUID();
        when(userService.findByRole(Role.SUPERVISOR)).thenReturn(new UsersByRoleResponse(List.of(
                new UsersByRoleResponse.UserSummary(id, "Supervisor Uno", "Supervisor", "Uno", "s1@gmail.com",
                        "S001", 2, List.of(Area.OPERATIONS, Area.LOGISTICS), true, null))));

        mvc.perform(get("/api/users/by-role/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[0].full_name").value("Supervisor Uno"))
                .andExpect(jsonPath("$.users[0].areas[1]").value(2))
                .andExpect(jsonPath("$.users[0].is_active").value(true))
                .andExpect(jsonPath("$.users[0].supervisor_id").value(nullValue()));
    }

    @Test
    void invalidRoleInPathIsRejected() throws Exception {
        mvc.perform(get("/api/users/by-role/7")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void supervisorQueryRequiresDate() throws Exception {
        mvc.perform(get("/api/users/by-supervisor/{id}", UUID.randomUUID()))
                .andExpect(status().isUnprocessableEntity());
    }
}
