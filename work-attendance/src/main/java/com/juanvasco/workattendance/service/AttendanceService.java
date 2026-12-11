package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.dto.request.CheckRequest;
import com.juanvasco.workattendance.dto.response.CheckResponse;
import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import com.juanvasco.workattendance.entity.attendance.CheckType;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.exception.CheckOutWithoutCheckInException;
import com.juanvasco.workattendance.exception.UserNotFoundException;
import com.juanvasco.workattendance.mapper.UserMapper;
import com.juanvasco.workattendance.repository.UserRepository;
import com.juanvasco.workattendance.repository.WorkAttendanceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Check-ins/check-outs and team attendance queries. */
@Service
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);

    private final UserRepository userRepository;
    private final WorkAttendanceRepository attendanceRepository;
    private final AttendancePolicy policy;

    public AttendanceService(UserRepository userRepository, WorkAttendanceRepository attendanceRepository,
                             AttendancePolicy policy) {
        this.userRepository = userRepository;
        this.attendanceRepository = attendanceRepository;
        this.policy = policy;
    }

    /**
     * Registers a check-in or check-out.
     * - First check-in of the day: opens the workday (on time, late or absent).
     * - Check-out without a check-in: error.
     * - Workday already closed: unchanged, responds success=false (duplicated check).
     */
    @Transactional
    public CheckResponse registerCheck(UUID userId, CheckRequest request, Instant timestamp) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException(userId.toString());
        }

        CheckType type = request.type();
        LocalDate workDate = policy.workDate(timestamp);
        Optional<WorkAttendance> existing = attendanceRepository.findByUserIdAndAttendanceDate(userId, workDate);

        if (existing.isEmpty()) {
            if (type != CheckType.IN) {
                throw new CheckOutWithoutCheckInException();
            }
            WorkAttendance opened = WorkAttendance.checkIn(userId, timestamp, policy);
            attendanceRepository.save(opened);
            log.info("Check in for user {} on {} with status {}", userId, workDate, opened.getStatus());
            return new CheckResponse(true, userId, type.code(), timestamp);
        }

        WorkAttendance attendance = existing.get();
        if (attendance.isClosed()) {
            log.info("Duplicated check for user {} on {}: workday already closed", userId, workDate);
            return new CheckResponse(false, userId, type.code(), timestamp);
        }

        attendance.registerCheck(type, timestamp);
        attendanceRepository.save(attendance);
        return new CheckResponse(true, userId, type.code(), timestamp);
    }

    /** A supervisor's team attendance for a date, using a single workday query. */
    @Transactional(readOnly = true)
    public TeamAttendanceResponse teamAttendance(UUID supervisorId, LocalDate date, Instant now) {
        List<User> team = userRepository.findBySupervisorIdOrderByFirstNameAscLastNameAsc(supervisorId);
        if (team.isEmpty()) {
            return new TeamAttendanceResponse(List.of());
        }

        Map<UUID, WorkAttendance> byUser = attendanceRepository
                .findByUserIdInAndAttendanceDate(team.stream().map(User::getId).toList(), date).stream()
                .collect(Collectors.toMap(WorkAttendance::getUserId, Function.identity()));

        return new TeamAttendanceResponse(team.stream()
                .map(user -> UserMapper.toTeamMember(user, byUser.get(user.getId()), now, policy))
                .toList());
    }
}
