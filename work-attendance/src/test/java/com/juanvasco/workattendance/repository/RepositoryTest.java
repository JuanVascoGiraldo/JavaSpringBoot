package com.juanvasco.workattendance.repository;

import com.juanvasco.workattendance.entity.attendance.CheckType;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.service.AttendancePolicy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Repositories against a real in-memory database (H2 in PostgreSQL mode)
 * with the schema created by the Flyway migrations.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RepositoryTest {

    private static final UUID SUPERVISOR_UNO = UUID.fromString("7441c8e7-394b-4b0e-90c5-3210fdd8f957");
    private static final UUID USER_UNO = UUID.fromString("8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b");
    private static final UUID USER_DOS = UUID.fromString("06754e32-e7fb-4115-a015-1c51c3b0a170");

    @Autowired private UserRepository users;
    @Autowired private WorkAttendanceRepository attendances;
    @Autowired private TestEntityManager em;

    private final AttendancePolicy policy = AttendancePolicy.defaults();
    private final Instant now = Instant.parse("2026-04-10T15:00:00Z");

    @Test
    void flywaySeedLoadsDemoUsersWithEnumsAndAreas() {
        User admin = users.findByEmail("juan@gmail.com").orElseThrow();

        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getAreas()).containsExactly(Area.HR);
        assertThat(users.findBySupervisorIdOrderByFirstNameAscLastNameAsc(SUPERVISOR_UNO))
                .extracting(User::getEmployeeNumber)
                .containsExactly("U002", "U001");
        assertThat(users.findByRoleOrderByFirstNameAscLastNameAsc(Role.SUPERVISOR)).hasSize(2);
    }

    @Test
    void savesAndUpdatesUserKeepingAreaOrder() {
        User user = new User("T100", "Test", "User", "test@mail.com", Role.USER,
                List.of(Area.IT, Area.OPERATIONS), SUPERVISOR_UNO, now);
        users.saveAndFlush(user);
        em.clear();

        User loaded = users.findByEmployeeNumber("T100").orElseThrow();
        assertThat(loaded.getAreas()).containsExactly(Area.IT, Area.OPERATIONS);
        loaded.setAreas(List.of(Area.FINANCE));
        loaded.setLastName("Updated");
        users.saveAndFlush(loaded);
        em.clear();

        User reloaded = users.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getLastName()).isEqualTo("Updated");
        assertThat(reloaded.getAreas()).containsExactly(Area.FINANCE);
    }

    @Test
    void duplicatedEmailIsRejectedByTheDatabase() {
        users.save(new User("T200", "A", "B", "dup@mail.com", Role.USER, List.of(Area.IT), null, now));
        users.save(new User("T201", "C", "D", "dup@mail.com", Role.USER, List.of(Area.IT), null, now));

        assertThatThrownBy(() -> users.flush()).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicatedWorkdayIsRejectedByTheDatabase() {
        attendances.save(WorkAttendance.checkIn(USER_UNO, now, policy));
        attendances.save(WorkAttendance.checkIn(USER_UNO, now.plusSeconds(60), policy));

        assertThatThrownBy(() -> attendances.flush()).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesAttendanceAndLoadsTeamInOneQuery() {
        WorkAttendance attendance = WorkAttendance.checkIn(USER_UNO, now, policy);
        attendance.registerCheck(CheckType.OUT, now.plusSeconds(8 * 3600));
        attendances.saveAndFlush(attendance);
        em.clear();

        List<WorkAttendance> team = attendances.findByUserIdInAndAttendanceDate(
                List.of(USER_UNO, USER_DOS), LocalDate.parse("2026-04-10"));

        assertThat(team).hasSize(1);
        assertThat(team.get(0).isClosed()).isTrue();
        assertThat(team.get(0).getCheckInTime()).isEqualTo(now);
    }
}
