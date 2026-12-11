package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.user.PasswordResetConfirmRequest;
import com.juanvasco.cleancash.dto.user.UpdatePasswordRequest;
import com.juanvasco.cleancash.entity.user.Recovery;
import com.juanvasco.cleancash.entity.user.User;
import com.juanvasco.cleancash.entity.user.UserEmail;
import com.juanvasco.cleancash.exception.RecoveryIsExpiredException;
import com.juanvasco.cleancash.exception.UserNotFoundException;
import com.juanvasco.cleancash.integration.mail.EmailNotificationService;
import com.juanvasco.cleancash.repository.RecoveryRepository;
import com.juanvasco.cleancash.repository.SessionRepository;
import com.juanvasco.cleancash.repository.UserEmailRepository;
import com.juanvasco.cleancash.repository.UserRepository;
import com.juanvasco.cleancash.security.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Password change (logged in) and password recovery by email link. */
@Service
public class PasswordService {

    public static final Duration RECOVERY_VALIDITY = Duration.ofMinutes(15);

    private final UserRepository users;
    private final UserEmailRepository emails;
    private final RecoveryRepository recoveries;
    private final SessionRepository sessions;
    private final PasswordHasher passwordHasher;
    private final CodeGenerator codes;
    private final EmailNotificationService notifications;
    private final TimeProvider time;

    public PasswordService(UserRepository users, UserEmailRepository emails, RecoveryRepository recoveries,
                           SessionRepository sessions, PasswordHasher passwordHasher, CodeGenerator codes,
                           EmailNotificationService notifications, TimeProvider time) {
        this.users = users;
        this.emails = emails;
        this.recoveries = recoveries;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.codes = codes;
        this.notifications = notifications;
        this.time = time;
    }

    /** Creates a recovery link (previous ones stop working) and sends it by email. */
    @Transactional
    public Instant requestReset(String email) {
        UserEmail userEmail = emails.findByValue(UserEmail.normalize(email))
                .orElseThrow(() -> new UserNotFoundException(email));
        Instant now = time.now();
        recoveries.findByUserId(userEmail.getUserId()).forEach(old -> {
            if (!old.isExpired(now)) {
                old.expire(now);
            }
        });
        Recovery recovery = recoveries.save(
                new Recovery(userEmail.getUserId(), codes.passwordResetToken(), RECOVERY_VALIDITY, now));
        notifications.sendPasswordReset(userEmail.getValue(), recovery);
        return recovery.getExpirationDate();
    }

    /** Sets a new password from the recovery link; the link can only be used once. */
    @Transactional
    public void confirmReset(PasswordResetConfirmRequest request) {
        InputRules.requireNewPassword(request.password(), request.rePassword());
        Recovery recovery = recoveries.findById(request.recoverId())
                .orElseThrow(() -> new UserNotFoundException(request.recoverId().toString()));
        Instant now = time.now();
        if (!recovery.validate(request.recoverToken(), now)) {
            throw new RecoveryIsExpiredException();
        }
        changePassword(recovery.getUserId(), request.password(), now);
    }

    @Transactional
    public void update(UUID userId, UpdatePasswordRequest request) {
        InputRules.requireNewPassword(request.password(), request.rePassword());
        changePassword(userId, request.password(), time.now());
    }

    private void changePassword(UUID userId, String newPassword, Instant now) {
        User user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId.toString()));
        user.updatePassword(passwordHasher.hash(newPassword), now);
        // A new password closes every open session
        sessions.findByUserId(userId).forEach(session -> session.expire(now));
        emails.findFirstByUserIdAndPrimaryTrue(userId)
                .ifPresent(email -> notifications.sendPasswordUpdated(email.getValue()));
    }
}
