package com.juanvasco.workattendance.dto.response;

import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserDetailResponse(UserData user) {

    public record UserData(
            UUID id,
            String employeeNumber,
            String firstName,
            String lastName,
            String email,
            boolean isActive,
            Role role,
            List<Area> areas,
            UUID supervisorId,
            Instant createdAt,
            Instant updatedAt,
            int attendanceStatus,
            String workHours) {
    }
}
