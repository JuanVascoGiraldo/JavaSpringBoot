package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** Email address of a user. The first one is the primary email. */
@Entity
@Table(name = "user_emails")
public class UserEmail {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, unique = true)
    private String value;

    @Column(name = "is_verified", nullable = false)
    private boolean verified;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserEmail() {
    }

    public UserEmail(UUID userId, String value, boolean primary, Instant now) {
        this.id = UuidV7.generate(now);
        this.userId = userId;
        this.value = normalize(value);
        this.primary = primary;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public void verify(Instant now) {
        this.verified = true;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getValue() { return value; }
    public boolean isVerified() { return verified; }
    public boolean isPrimary() { return primary; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
