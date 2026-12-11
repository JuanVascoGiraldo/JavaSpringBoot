package com.juanvasco.workattendance.controller.user;

import com.juanvasco.workattendance.config.RequestTimestamp;
import com.juanvasco.workattendance.dto.request.CreateUserRequest;
import com.juanvasco.workattendance.dto.request.LoginRequest;
import com.juanvasco.workattendance.dto.request.UpdateUserRequest;
import com.juanvasco.workattendance.dto.response.UserDetailResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.dto.response.UsersByRoleResponse;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/** Employee management. The OpenAPI documentation lives in {@link UserApi}. */
@RestController
@RequestMapping("/api/users")
public class UserController implements UserApi {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Override
    @PostMapping({"", "/"})
    public UserIdResponse create(@Valid @RequestBody CreateUserRequest request) {
        return userService.create(request);
    }

    @Override
    @PutMapping("/{userId}")
    public UserIdResponse update(@PathVariable UUID userId, @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(userId, request);
    }

    @Override
    @PostMapping("/login")
    public UserIdResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @Override
    @GetMapping("/{userId}")
    public UserDetailResponse getById(@PathVariable UUID userId, @RequestTimestamp Instant timestamp) {
        return userService.getDetail(userId, timestamp);
    }

    @Override
    @GetMapping("/by-role/{role}")
    public UsersByRoleResponse getByRole(@PathVariable Role role) {
        return userService.findByRole(role);
    }
}
