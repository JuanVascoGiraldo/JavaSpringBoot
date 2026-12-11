package com.juanvasco.workattendance.controller.attendance;

import com.juanvasco.workattendance.dto.request.CheckRequest;
import com.juanvasco.workattendance.dto.response.CheckResponse;
import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** OpenAPI documentation of the attendance endpoints (checks and the supervisor's team view). */
@Tag(name = "attendance", description = "Check-ins, check-outs and team attendance")
public interface AttendanceApi {

    @Operation(summary = "Register a check-in (1) or check-out (2)",
            description = "The optional TIMESTAMP header sets the time of the check.")
    @Parameter(name = "TIMESTAMP", in = ParameterIn.HEADER, required = false,
            description = "Time of the event (ISO-8601). Defaults to the server time.",
            example = "2026-04-10T15:05:00Z")
    @ApiResponse(responseCode = "200", description = "success=true if registered, false if the workday was already closed")
    @ApiResponse(responseCode = "400", description = "Check-out without check-in, check-out before check-in, or invalid TIMESTAMP")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    CheckResponse check(UUID userId, CheckRequest request,
                        @Parameter(hidden = true) Instant timestamp);

    @Operation(summary = "Get a supervisor's team attendance for a date",
            description = "Employees without a workday that date appear as absent (status 4).")
    @Parameter(name = "TIMESTAMP", in = ParameterIn.HEADER, required = false,
            description = "Time of the event (ISO-8601). Defaults to the server time.",
            example = "2026-04-10T15:05:00Z")
    TeamAttendanceResponse getBySupervisor(UUID supervisorId, LocalDate date,
                                           @Parameter(hidden = true) Instant timestamp);
}
