package com.juanvasco.workattendance.mapper;

import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import com.juanvasco.workattendance.dto.response.UserDetailResponse;
import com.juanvasco.workattendance.dto.response.UsersByRoleResponse;
import com.juanvasco.workattendance.entity.attendance.AttendanceStatus;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.service.AttendancePolicy;

import java.time.Duration;
import java.time.Instant;

/** Maps entities to response DTOs: the API never exposes JPA entities directly. */
public final class UserMapper {

    private UserMapper() {
    }

    public static UsersByRoleResponse.UserSummary toSummary(User user) {
        return new UsersByRoleResponse.UserSummary(
                user.getId(), user.getFullName(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getEmployeeNumber(), user.getRole().code(), user.getAreas(), user.isActive(),
                user.getSupervisorId());
    }

    public static UserDetailResponse toDetail(User user, WorkAttendance today, Instant now, AttendancePolicy policy) {
        return new UserDetailResponse(new UserDetailResponse.UserData(
                user.getId(), user.getEmployeeNumber(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.isActive(), user.getRole(), user.getAreas(), user.getSupervisorId(),
                user.getCreatedAt(), user.getUpdatedAt(),
                statusCode(today), workHours(today, now, policy)));
    }

    public static TeamAttendanceResponse.MemberAttendance toTeamMember(User user, WorkAttendance attendance,
                                                                       Instant now, AttendancePolicy policy) {
        return new TeamAttendanceResponse.MemberAttendance(
                user.getId(), user.getFullName(), user.getAreas(), user.getEmployeeNumber(),
                statusCode(attendance), workHours(attendance, now, policy));
    }

    /** No registered workday = absent. */
    private static int statusCode(WorkAttendance attendance) {
        return attendance != null ? attendance.getStatus().code() : AttendanceStatus.ABSENT.code();
    }

    private static String workHours(WorkAttendance attendance, Instant now, AttendancePolicy policy) {
        Duration worked = attendance != null ? attendance.workedTime(now, policy) : Duration.ZERO;
        return formatDuration(worked);
    }

    /** HH:MM:SS, the format the frontend expects. */
    public static String formatDuration(Duration duration) {
        long seconds = Math.max(0, duration.getSeconds());
        return String.format("%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }
}
