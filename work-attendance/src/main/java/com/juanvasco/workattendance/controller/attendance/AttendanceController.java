package com.juanvasco.workattendance.controller.attendance;

import com.juanvasco.workattendance.config.RequestTimestamp;
import com.juanvasco.workattendance.dto.request.CheckRequest;
import com.juanvasco.workattendance.dto.response.CheckResponse;
import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import com.juanvasco.workattendance.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Checks and team attendance. Shares the /api/users prefix with UserController.
 * The OpenAPI documentation lives in {@link AttendanceApi}.
 */
@RestController
@RequestMapping("/api/users")
public class AttendanceController implements AttendanceApi {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Override
    @PostMapping("/{userId}/check")
    public CheckResponse check(@PathVariable UUID userId, @Valid @RequestBody CheckRequest request,
                               @RequestTimestamp Instant timestamp) {
        return attendanceService.registerCheck(userId, request, timestamp);
    }

    @Override
    @GetMapping("/by-supervisor/{supervisorId}")
    public TeamAttendanceResponse getBySupervisor(
            @PathVariable UUID supervisorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestTimestamp Instant timestamp) {
        return attendanceService.teamAttendance(supervisorId, date, timestamp);
    }
}
