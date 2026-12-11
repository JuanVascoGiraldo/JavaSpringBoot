package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Login session. The JWT carries its id and random token; a request is authenticated only
 * while the session exists, the token matches and it has not expired, so logging out or
 * logging in again revokes older JWTs immediately.
 */
@Entity
@Table(name = "sessions")
public class Session {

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

    protected Session() {
    }

    public Session(UUID userId, String token, Duration validity, Instant now) {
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

    public boolean isActive(Instant now) {
        return !isExpired(now);
    }

    public boolean accepts(String candidate, Instant now) {
        return token.equals(candidate) && isActive(now);
    }

    public void expire(Instant now) {
        if (isActive(now)) {
            this.expirationDate = now.minus(Duration.ofDays(1));
            this.updatedAt = now;
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getToken() { return token; }
    public Instant getExpirationDate() { return expirationDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
