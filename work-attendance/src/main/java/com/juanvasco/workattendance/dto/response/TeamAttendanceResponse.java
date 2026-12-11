package com.juanvasco.workattendance.dto.response;

import com.juanvasco.workattendance.entity.user.Area;

import java.util.List;
import java.util.UUID;

public record TeamAttendanceResponse(List<MemberAttendance> users) {

    public record MemberAttendance(
            UUID id,
            String fullName,
            List<Area> areas,
            String employeeNumber,
            int attendanceStatus,
            String workHours) {
    }
}
