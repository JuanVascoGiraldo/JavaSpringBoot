package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.dto.request.CreateUserRequest;
import com.juanvasco.workattendance.dto.request.LoginRequest;
import com.juanvasco.workattendance.dto.request.UpdateUserRequest;
import com.juanvasco.workattendance.dto.response.UserDetailResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.dto.response.UsersByRoleResponse;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.exception.EmailAlreadyExistsException;
import com.juanvasco.workattendance.exception.EmployeeNumberAlreadyExistsException;
import com.juanvasco.workattendance.exception.InvalidEmployeeNumberException;
import com.juanvasco.workattendance.exception.SupervisorNotFoundException;
import com.juanvasco.workattendance.exception.UserNotFoundException;
import com.juanvasco.workattendance.mapper.UserMapper;
import com.juanvasco.workattendance.repository.UserRepository;
import com.juanvasco.workattendance.repository.WorkAttendanceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Employee management: creation, updates, login and queries. */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final WorkAttendanceRepository attendanceRepository;
    private final AttendancePolicy policy;
    private final Clock clock;

    public UserService(UserRepository userRepository, WorkAttendanceRepository attendanceRepository,
                       AttendancePolicy policy, Clock clock) {
        this.userRepository = userRepository;
        this.attendanceRepository = attendanceRepository;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public UserIdResponse create(CreateUserRequest request) {
        log.info("Creating user with employee number {}", request.employeeNumber());

        if (userRepository.findByEmail(User.normalizeEmail(request.email())).isPresent()) {
            throw new EmailAlreadyExistsException(request.email());
        }
        if (userRepository.findByEmployeeNumber(request.employeeNumber().trim()).isPresent()) {
            throw new EmployeeNumberAlreadyExistsException(request.employeeNumber());
        }
        validateSupervisor(request.supervisorId());

        User user = new User(request.employeeNumber(), request.firstName(), request.lastName(), request.email(),
                request.role(), request.areas(), request.supervisorId(), Instant.now(clock));
        userRepository.save(user);

        log.info("User {} created", user.getId());
        return new UserIdResponse(true, user.getId());
    }

    /** Partial update: only the fields present in the request are changed. */
    @Transactional
    public UserIdResponse update(UUID userId, UpdateUserRequest request) {
        User user = findUser(userId);

        if (request.email() != null && !User.normalizeEmail(request.email()).equals(user.getEmail())) {
            userRepository.findByEmail(User.normalizeEmail(request.email()))
                    .filter(other -> !other.getId().equals(userId))
                    .ifPresent(other -> { throw new EmailAlreadyExistsException(request.email()); });
            user.setEmail(request.email());
        }
        if (request.employeeNumber() != null && !request.employeeNumber().trim().equals(user.getEmployeeNumber())) {
            userRepository.findByEmployeeNumber(request.employeeNumber().trim())
                    .filter(other -> !other.getId().equals(userId))
                    .ifPresent(other -> { throw new EmployeeNumberAlreadyExistsException(request.employeeNumber()); });
            user.setEmployeeNumber(request.employeeNumber());
        }
        if (request.supervisorId() != null && !Objects.equals(request.supervisorId(), user.getSupervisorId())) {
            validateSupervisor(request.supervisorId());
            user.setSupervisorId(request.supervisorId());
        }
        if (request.firstName() != null) user.setFirstName(request.firstName());
        if (request.lastName() != null) user.setLastName(request.lastName());
        if (request.role() != null) user.setRole(request.role());
        if (request.areas() != null) user.setAreas(request.areas());
        if (request.isActive() != null) user.setActive(request.isActive());
        user.setUpdatedAt(Instant.now(clock));

        // The entity is managed by JPA: changes are flushed when the transaction commits.
        return new UserIdResponse(true, user.getId());
    }

    /** Simple login: email + employee number (the Keycloak mode adds real authentication). */
    @Transactional(readOnly = true)
    public UserIdResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(User.normalizeEmail(request.email()))
                .orElseThrow(() -> new UserNotFoundException(request.email()));
        if (!user.verifyEmployeeNumber(request.employeeNumber())) {
            throw new InvalidEmployeeNumberException();
        }
        return new UserIdResponse(true, user.getId());
    }

    /** Employee details with the status and worked hours of the current workday. */
    @Transactional(readOnly = true)
    public UserDetailResponse getDetail(UUID userId, Instant now) {
        User user = findUser(userId);
        WorkAttendance today = attendanceRepository
                .findByUserIdAndAttendanceDate(userId, policy.workDate(now))
                .orElse(null);
        return UserMapper.toDetail(user, today, now, policy);
    }

    @Transactional(readOnly = true)
    public UsersByRoleResponse findByRole(Role role) {
        return new UsersByRoleResponse(userRepository.findByRoleOrderByFirstNameAscLastNameAsc(role).stream()
                .map(UserMapper::toSummary)
                .toList());
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId.toString()));
    }

    /** The assigned supervisor must exist and cannot have the USER role. */
    private void validateSupervisor(UUID supervisorId) {
        if (supervisorId == null) {
            return;
        }
        boolean valid = userRepository.findById(supervisorId)
                .map(supervisor -> supervisor.getRole() != Role.USER)
                .orElse(false);
        if (!valid) {
            throw new SupervisorNotFoundException(supervisorId);
        }
    }
}
