package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.exception.NeedToSendAgainException;
import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** 6-digit code sent by email to verify an address. Three wrong attempts expire it. */
@Entity
@Table(name = "verifications")
public class Verification {

    public static final int MAX_ATTEMPTS = 3;

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    /** Email address being verified. */
    @Column(name = "value_id", nullable = false)
    private String valueId;

    @Column(nullable = false, length = 16)
    private String code;

    @Column(name = "is_valid", nullable = false)
    private boolean valid;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "expiration_date", nullable = false)
    private Instant expirationDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Verification() {
    }

    public Verification(UUID userId, String email, String code, Duration validity, Instant now) {
        this.id = UuidV7.generate(now);
        this.userId = userId;
        this.valueId = email;
        this.code = code;
        this.valid = true;
        this.expirationDate = now.plus(validity);
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isExpired(Instant now) {
        return expirationDate.isBefore(now);
    }

    public boolean isActive(Instant now) {
        return valid && !isExpired(now);
    }

    public void expire(Instant now) {
        this.expirationDate = now.minus(Duration.ofDays(1));
        this.updatedAt = now;
    }

    /** Checks a code. A wrong code counts as an attempt; after three, the code expires. */
    public boolean verify(String candidate, Instant now) {
        if (isExpired(now)) {
            throw new NeedToSendAgainException();
        }
        if (!code.equals(candidate)) {
            attempts++;
            updatedAt = now;
            if (attempts >= MAX_ATTEMPTS) {
                expire(now);
            }
            return false;
        }
        valid = true;
        expire(now);
        return true;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getValueId() { return valueId; }
    public String getCode() { return code; }
    public int getAttempts() { return attempts; }
    public Instant getExpirationDate() { return expirationDate; }
}
