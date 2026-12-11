package com.juanvasco.workattendance.dto.request;

import com.juanvasco.workattendance.entity.attendance.CheckType;
import jakarta.validation.constraints.NotNull;

public record CheckRequest(@NotNull CheckType type) {
}
