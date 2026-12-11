package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.entity.user.UserEmail;
import com.juanvasco.cleancash.entity.user.Verification;
import com.juanvasco.cleancash.exception.EmailAlreadyVerifiedException;
import com.juanvasco.cleancash.exception.UserNotFoundException;
import com.juanvasco.cleancash.exception.VerificationNotFoundException;
import com.juanvasco.cleancash.integration.mail.EmailNotificationService;
import com.juanvasco.cleancash.repository.UserEmailRepository;
import com.juanvasco.cleancash.repository.VerificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Email verification with a 6-digit code valid for 15 minutes and 3 attempts. */
@Service
public class EmailVerificationService {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(15);

    private final UserEmailRepository emails;
    private final VerificationRepository verifications;
    private final CodeGenerator codes;
    private final EmailNotificationService notifications;
    private final TimeProvider time;

    public EmailVerificationService(UserEmailRepository emails, VerificationRepository verifications,
                                    CodeGenerator codes, EmailNotificationService notifications, TimeProvider time) {
        this.emails = emails;
        this.verifications = verifications;
        this.codes = codes;
        this.notifications = notifications;
        this.time = time;
    }

    /** Sends a code; if there is still an active one, the same code is sent again. */
    @Transactional
    public Instant send(UUID userId) {
        UserEmail email = primaryEmail(userId);
        if (email.isVerified()) {
            throw new EmailAlreadyVerifiedException(email.getValue());
        }
        Instant now = time.now();
        Verification verification = verifications.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(v -> v.isActive(now) && v.getValueId().equals(email.getValue()))
                .findFirst()
                .orElseGet(() -> verifications.save(
                        new Verification(userId, email.getValue(), codes.emailCode(), CODE_VALIDITY, now)));
        notifications.sendVerification(email.getValue(), verification);
        return verification.getExpirationDate();
    }

    /** True when the code is right. A wrong code counts as an attempt; after 3 the code expires. */
    @Transactional
    public boolean validate(UUID userId, String code) {
        UserEmail email = primaryEmail(userId);
        if (email.isVerified()) {
            return false;
        }
        Instant now = time.now();
        Verification verification = verifications.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(v -> !v.isExpired(now) && v.getValueId().equals(email.getValue()))
                .findFirst()
                .orElseThrow(() -> new VerificationNotFoundException(email.getValue()));
        if (!verification.verify(code, now)) {
            return false;
        }
        email.verify(now);
        return true;
    }

    private UserEmail primaryEmail(UUID userId) {
        return emails.findFirstByUserIdAndPrimaryTrue(userId)
                .orElseThrow(() -> new UserNotFoundException(userId.toString()));
    }
}
