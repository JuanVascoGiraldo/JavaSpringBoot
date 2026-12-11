package com.juanvasco.workattendance.dto.response;

import com.juanvasco.workattendance.entity.user.Area;

import java.util.List;
import java.util.UUID;

public record UsersByRoleResponse(List<UserSummary> users) {

    public record UserSummary(
            UUID id,
            String fullName,
            String firstName,
            String lastName,
            String email,
            String employeeNumber,
            int role,
            List<Area> areas,
            boolean isActive,
            UUID supervisorId) {
    }
}
