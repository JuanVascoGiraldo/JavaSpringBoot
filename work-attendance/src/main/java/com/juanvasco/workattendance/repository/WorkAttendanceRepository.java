package com.juanvasco.workattendance.repository;

import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Workdays. One row per employee and date (unique constraint in the database). */
@Repository
public interface WorkAttendanceRepository extends JpaRepository<WorkAttendance, UUID> {

    Optional<WorkAttendance> findByUserIdAndAttendanceDate(UUID userId, LocalDate attendanceDate);

    /** Workdays of several employees in a single query (avoids N+1 in the supervisor view). */
    List<WorkAttendance> findByUserIdInAndAttendanceDate(Collection<UUID> userIds, LocalDate attendanceDate);
}
