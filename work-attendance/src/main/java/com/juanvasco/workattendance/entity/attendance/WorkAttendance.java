package com.juanvasco.workattendance.entity.attendance;

import com.juanvasco.workattendance.exception.CheckOutBeforeCheckInException;
import com.juanvasco.workattendance.service.AttendancePolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * An employee's workday: one check-in and, optionally, one check-out.
 * The unique constraint (user_id, attendance_date) prevents duplicated workdays.
 */
@Entity
@Table(name = "work_attendances",
        uniqueConstraints = @UniqueConstraint(name = "uk_attendance_user_date",
                columnNames = {"user_id", "attendance_date"}))
public class WorkAttendance {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "check_in_time", nullable = false)
    private Instant checkInTime;

    @Column(name = "check_out_time")
    private Instant checkOutTime;

    @Column(nullable = false)
    private AttendanceStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected WorkAttendance() {
    }

    /** Opens the workday with the employee's check-in; the status depends on the time. */
    public static WorkAttendance checkIn(UUID userId, Instant timestamp, AttendancePolicy policy) {
        WorkAttendance attendance = new WorkAttendance();
        attendance.id = UUID.randomUUID();
        attendance.userId = userId;
        attendance.attendanceDate = policy.workDate(timestamp);
        attendance.checkInTime = timestamp;
        attendance.status = policy.statusForCheckIn(timestamp);
        attendance.createdAt = timestamp;
        attendance.updatedAt = timestamp;
        return attendance;
    }

    public boolean isClosed() {
        return checkOutTime != null;
    }

    /**
     * Registers a check on an already open workday.
     * A repeated check-in changes nothing; a check-out closes the workday.
     */
    public void registerCheck(CheckType type, Instant timestamp) {
        if (type == CheckType.OUT) {
            if (timestamp.isBefore(checkInTime)) {
                throw new CheckOutBeforeCheckInException();
            }
            checkOutTime = timestamp;
            if (status == AttendanceStatus.OPEN) {
                status = AttendanceStatus.COMPLETE;
            }
        }
        updatedAt = timestamp;
    }

    /**
     * Hours worked as of the query time.
     * - Absent: 0.
     * - Check-in and check-out: check-out - check-in.
     * - Only check-in and the workday is today: now - check-in.
     * - Only check-in and the workday is over: official check-out time - check-in.
     */
    public Duration workedTime(Instant now, AttendancePolicy policy) {
        if (status == AttendanceStatus.ABSENT) {
            return Duration.ZERO;
        }
        Instant end;
        if (checkOutTime != null) {
            end = checkOutTime;
        } else if (policy.workDate(now).equals(attendanceDate)) {
            end = now;
        } else {
            end = policy.endOfWorkday(attendanceDate);
        }
        Duration worked = Duration.between(checkInTime, end);
        return worked.isNegative() ? Duration.ZERO : worked;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public LocalDate getAttendanceDate() { return attendanceDate; }
    public Instant getCheckInTime() { return checkInTime; }
    public Instant getCheckOutTime() { return checkOutTime; }
    public AttendanceStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
