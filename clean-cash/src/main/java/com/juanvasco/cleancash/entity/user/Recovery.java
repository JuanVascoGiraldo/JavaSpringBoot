package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Password recovery token sent by email. It can be used only once. */
@Entity
@Table(name = "recoveries")
public class Recovery {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 64)
    private String token;

    @Column(name = "expiration_date", nullable = false)
    private Instant expirationDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Recovery() {
    }

    public Recovery(UUID userId, String token, Duration validity, Instant now) {
        this.id = UuidV7.generate(now);
        this.userId = userId;
        this.token = token;
        this.expirationDate = now.plus(validity);
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isExpired(Instant now) {
        return expirationDate.isBefore(now);
    }

    /** Valid token: consumes the recovery so the link cannot be reused. */
    public boolean validate(String candidate, Instant now) {
        if (isExpired(now) || !token.equals(candidate)) {
            return false;
        }
        expire(now);
        return true;
    }

    public void expire(Instant now) {
        this.expirationDate = now.minusMillis(1);
        this.token = UUID.randomUUID().toString();
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getToken() { return token; }
    public Instant getExpirationDate() { return expirationDate; }
}
