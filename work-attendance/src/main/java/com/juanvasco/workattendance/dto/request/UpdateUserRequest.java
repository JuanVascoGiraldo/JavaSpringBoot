package com.juanvasco.workattendance.dto.request;

import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Partial update: only the fields that are sent change (null fields are ignored). */
public record UpdateUserRequest(
        @Size(min = 1, max = 100) String firstName,
        @Size(min = 1, max = 100) String lastName,
        @Email @Size(max = 255) String email,
        @Size(min = 1, max = 50) String employeeNumber,
        Role role,
        @Size(min = 1) List<@NotNull Area> areas,
        UUID supervisorId,
        Boolean isActive) {
}
