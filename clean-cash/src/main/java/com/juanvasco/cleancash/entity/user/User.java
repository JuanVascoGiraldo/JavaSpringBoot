package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** CleanCash account. Emails, sessions, transactions and goals live in their own tables. */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 32)
    private String username;

    /** Argon2 hash, never the plain password. */
    @Column(nullable = false)
    private String password;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Column(nullable = false)
    private Genre genre;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected User() {
    }

    public User(String name, String lastName, String username, String passwordHash,
                LocalDate birthDate, Genre genre, Instant now) {
        this.id = UuidV7.generate(now);
        this.name = name.trim();
        this.lastName = lastName.trim();
        this.username = username.trim();
        this.password = passwordHash;
        this.birthDate = birthDate;
        this.genre = genre != null ? genre : Genre.OTHER;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public String getFullName() {
        return (name + " " + lastName).trim();
    }

    public void updatePassword(String passwordHash, Instant now) {
        this.password = passwordHash;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getLastName() { return lastName; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public LocalDate getBirthDate() { return birthDate; }
    public Genre getGenre() { return genre; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
