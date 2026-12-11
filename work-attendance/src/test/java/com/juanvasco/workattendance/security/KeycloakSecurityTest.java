package com.juanvasco.workattendance.security;

import com.juanvasco.workattendance.config.ApplicationConfig;
import com.juanvasco.workattendance.controller.attendance.AttendanceController;
import com.juanvasco.workattendance.controller.user.UserController;
import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.service.AttendanceService;
import com.juanvasco.workattendance.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Authorization rules with the Keycloak profile enabled (mocked JWTs, no real server). */
@WebMvcTest(controllers = {UserController.class, AttendanceController.class}, properties = "app.security.enabled=true")
@Import({SecurityConfig.class, ApplicationConfig.class})
class KeycloakSecurityTest {

    private static final String CREATE_BODY = """
            {"first_name": "Ana", "last_name": "López", "email": "ana@mail.com",
             "employee_number": "U100", "role": 1, "areas": [1]}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private UserService userService;
    @MockitoBean private AttendanceService attendanceService;

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/users/{id}", UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminsCanCreateUsers() throws Exception {
        when(userService.create(any())).thenReturn(new UserIdResponse(true, UUID.randomUUID()));

        mvc.perform(post("/api/users/").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/users/").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void supervisorsCanSeeTheirTeam() throws Exception {
        when(attendanceService.teamAttendance(any(), any(), any())).thenReturn(new TeamAttendanceResponse(List.of()));

        mvc.perform(get("/api/users/by-supervisor/{id}", UUID.randomUUID()).param("date", "2026-04-10")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SUPERVISOR"))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/users/by-supervisor/{id}", UUID.randomUUID()).param("date", "2026-04-10")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginIsPublic() throws Exception {
        when(userService.login(any())).thenReturn(new UserIdResponse(true, UUID.randomUUID()));

        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"u1@gmail.com\", \"employee_number\": \"U001\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void keycloakRealmRolesBecomeSpringAuthorities() {
        Jwt token = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("preferred_username", "s1")
                .claim("realm_access", Map.of("roles", List.of("supervisor", "offline_access")))
                .issuedAt(Instant.now())
                .build();

        var authentication = new KeycloakJwtAuthenticationConverter().convert(token);

        assertThat(authentication.getName()).isEqualTo("s1");
        assertThat(authentication.getAuthorities()).extracting(Object::toString)
                .contains("ROLE_SUPERVISOR", "ROLE_OFFLINE_ACCESS");
    }
}
