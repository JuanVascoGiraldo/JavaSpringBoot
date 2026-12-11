package com.juanvasco.workattendance.entity.user;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Employee. */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "employee_number", nullable = false, unique = true, length = 50)
    private String employeeNumber;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(nullable = false)
    private Role role;

    /** An employee can belong to several areas (user_areas table). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_areas", joinColumns = @JoinColumn(name = "user_id"))
    @OrderColumn(name = "area_order")
    @Column(name = "area", nullable = false)
    private List<Area> areas = new ArrayList<>();

    @Column(name = "supervisor_id")
    private UUID supervisorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic locking: two concurrent updates cannot overwrite each other. */
    @Version
    private Long version;

    protected User() {
    }

    public User(String employeeNumber, String firstName, String lastName, String email, Role role,
                List<Area> areas, UUID supervisorId, Instant now) {
        this.id = UUID.randomUUID();
        this.active = true;
        this.createdAt = now;
        this.updatedAt = now;
        this.role = role;
        this.supervisorId = supervisorId;
        setEmployeeNumber(employeeNumber);
        setFirstName(firstName);
        setLastName(lastName);
        setEmail(email);
        setAreas(areas);
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public boolean verifyEmployeeNumber(String candidate) {
        return candidate != null && employeeNumber.equals(candidate.trim());
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public UUID getId() { return id; }
    public String getEmployeeNumber() { return employeeNumber; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public boolean isActive() { return active; }
    public Role getRole() { return role; }
    public List<Area> getAreas() { return List.copyOf(areas); }
    public UUID getSupervisorId() { return supervisorId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void setEmployeeNumber(String employeeNumber) { this.employeeNumber = employeeNumber.trim(); }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setEmail(String email) { this.email = normalizeEmail(email); }
    public void setActive(boolean active) { this.active = active; }
    public void setRole(Role role) { this.role = role; }
    public void setSupervisorId(UUID supervisorId) { this.supervisorId = supervisorId; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    /** Replaces the areas, keeping their order and removing duplicates. */
    public void setAreas(List<Area> areas) {
        List<Area> unique = new ArrayList<>(new LinkedHashSet<>(areas));
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("A user must belong to at least one area");
        }
        this.areas.clear();
        this.areas.addAll(unique);
    }
}
