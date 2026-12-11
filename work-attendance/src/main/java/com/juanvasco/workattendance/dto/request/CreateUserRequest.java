package com.juanvasco.workattendance.dto.request;

import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateUserRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 50) String employeeNumber,
        @NotNull Role role,
        @NotEmpty List<@NotNull Area> areas,
        UUID supervisorId) {
}
