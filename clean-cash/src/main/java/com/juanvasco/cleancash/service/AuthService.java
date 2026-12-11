package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.user.LoginRequest;
import com.juanvasco.cleancash.dto.user.LoginResponse;
import com.juanvasco.cleancash.dto.user.SessionValidationResponse;
import com.juanvasco.cleancash.entity.user.Session;
import com.juanvasco.cleancash.entity.user.User;
import com.juanvasco.cleancash.entity.user.UserEmail;
import com.juanvasco.cleancash.exception.PasswordDontMatchException;
import com.juanvasco.cleancash.exception.UserNotFoundException;
import com.juanvasco.cleancash.repository.SessionRepository;
import com.juanvasco.cleancash.repository.UserEmailRepository;
import com.juanvasco.cleancash.repository.UserRepository;
import com.juanvasco.cleancash.security.JwtService;
import com.juanvasco.cleancash.security.PasswordHasher;
import com.juanvasco.cleancash.security.SessionClaims;
import com.juanvasco.cleancash.security.SessionValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Login, logout and session validation. Only one session per user is active at a time. */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final UserEmailRepository emails;
    private final SessionRepository sessions;
    private final PasswordHasher passwordHasher;
    private final JwtService jwtService;
    private final SessionValidator sessionValidator;
    private final CodeGenerator codes;
    private final TimeProvider time;
    private final Duration sessionValidity;

    public AuthService(UserRepository users, UserEmailRepository emails, SessionRepository sessions,
                       PasswordHasher passwordHasher, JwtService jwtService, SessionValidator sessionValidator,
                       CodeGenerator codes, TimeProvider time, AppProperties properties) {
        this.users = users;
        this.emails = emails;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.jwtService = jwtService;
        this.sessionValidator = sessionValidator;
        this.codes = codes;
        this.time = time;
        this.sessionValidity = Duration.ofHours(properties.security().sessionHours());
    }

    /** Opens a new session and closes the previous ones. */
    @Transactional
    public LoginResponse login(LoginRequest request) {
        InputRules.requireValidPassword(request.password());
        UserEmail email = emails.findByValue(UserEmail.normalize(request.email()))
                .orElseThrow(() -> new UserNotFoundException(null));
        User user = users.findById(email.getUserId()).orElseThrow(() -> new UserNotFoundException(null));
        if (!passwordHasher.matches(request.password(), user.getPassword())) {
            throw new PasswordDontMatchException();
        }
        Instant now = time.now();
        if (passwordHasher.needsRehash(user.getPassword())) {
            user.updatePassword(passwordHasher.hash(request.password()), now);
        }
        expireSessions(user.getId(), now);
        Session session = sessions.save(new Session(user.getId(), codes.sessionToken(), sessionValidity, now));
        log.info("User {} logged in", user.getId());
        return new LoginResponse(jwtService.sign(SessionClaims.of(session)), session.getExpirationDate());
    }

    @Transactional
    public void logout(UUID userId) {
        expireSessions(userId, time.now());
    }

    public SessionValidationResponse validate(String token) {
        return sessionValidator.validate(token)
                .map(valid -> new SessionValidationResponse(valid.userId(), valid.validUntil(), true))
                .orElseGet(SessionValidationResponse::invalid);
    }

    private void expireSessions(UUID userId, Instant now) {
        sessions.findByUserId(userId).forEach(session -> session.expire(now));
    }
}
