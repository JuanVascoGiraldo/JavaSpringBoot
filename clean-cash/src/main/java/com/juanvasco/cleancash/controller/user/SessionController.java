package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.LoginRequest;
import com.juanvasco.cleancash.dto.user.LoginResponse;
import com.juanvasco.cleancash.dto.user.SessionValidationResponse;
import com.juanvasco.cleancash.dto.user.ValidateSessionRequest;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/** Login, logout and session validation. Documentation in {@link SessionApi}. */
@RestController
@RequestMapping("/api/users")
public class SessionController implements SessionApi {

    private final AuthService auth;

    public SessionController(AuthService auth) {
        this.auth = auth;
    }

    @Override
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }

    @Override
    @PostMapping("/logout")
    public Map<String, Object> logout(@CurrentUser UUID userId) {
        auth.logout(userId);
        return Map.of();
    }

    @Override
    @PostMapping("/sessions/validate")
    public SessionValidationResponse validate(@Valid @RequestBody ValidateSessionRequest request) {
        return auth.validate(request.token());
    }
}
