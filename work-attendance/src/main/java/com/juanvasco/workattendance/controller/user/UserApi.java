package com.juanvasco.workattendance.controller.user;

import com.juanvasco.workattendance.dto.request.CreateUserRequest;
import com.juanvasco.workattendance.dto.request.LoginRequest;
import com.juanvasco.workattendance.dto.request.UpdateUserRequest;
import com.juanvasco.workattendance.dto.response.UserDetailResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.dto.response.UsersByRoleResponse;
import com.juanvasco.workattendance.entity.user.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.Instant;
import java.util.UUID;

/**
 * OpenAPI documentation of the employee endpoints. The controller implements this interface,
 * so it only keeps the routes and the delegation to the service.
 */
@Tag(name = "users", description = "Employee management, login and queries")
public interface UserApi {

    @Operation(summary = "Create an employee")
    @ApiResponse(responseCode = "200", description = "Employee created")
    @ApiResponse(responseCode = "400", description = "Email or employee number already registered, or invalid supervisor")
    @ApiResponse(responseCode = "422", description = "Invalid body")
    UserIdResponse create(CreateUserRequest request);

    @Operation(summary = "Partially update an employee", description = "Only the fields present in the body change.")
    @ApiResponse(responseCode = "200", description = "Employee updated")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    UserIdResponse update(UUID userId, UpdateUserRequest request);

    @Operation(summary = "Log in with email and employee number")
    @ApiResponse(responseCode = "200", description = "Valid credentials; returns the user id")
    @ApiResponse(responseCode = "401", description = "Wrong employee number")
    @ApiResponse(responseCode = "404", description = "Unknown email")
    UserIdResponse login(LoginRequest request);

    @Operation(summary = "Get an employee with today's attendance status and worked hours")
    @Parameter(name = "TIMESTAMP", in = ParameterIn.HEADER, required = false,
            description = "Time of the event (ISO-8601). Defaults to the server time.",
            example = "2026-04-10T15:05:00Z")
    @ApiResponse(responseCode = "200", description = "Employee with the status and hours of the current workday")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    UserDetailResponse getById(UUID userId,
                               @Parameter(hidden = true) Instant timestamp);

    @Operation(summary = "List employees by role", description = "Roles: 1 = USER, 2 = SUPERVISOR, 3 = ADMIN.")
    UsersByRoleResponse getByRole(Role role);
}
