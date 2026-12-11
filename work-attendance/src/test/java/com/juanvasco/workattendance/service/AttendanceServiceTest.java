package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.dto.request.CheckRequest;
import com.juanvasco.workattendance.dto.response.CheckResponse;
import com.juanvasco.workattendance.dto.response.TeamAttendanceResponse;
import com.juanvasco.workattendance.entity.attendance.AttendanceStatus;
import com.juanvasco.workattendance.entity.attendance.CheckType;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.exception.CheckOutWithoutCheckInException;
import com.juanvasco.workattendance.exception.UserNotFoundException;
import com.juanvasco.workattendance.repository.UserRepository;
import com.juanvasco.workattendance.repository.WorkAttendanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private WorkAttendanceRepository attendanceRepository;

    private final AttendancePolicy policy = AttendancePolicy.defaults();
    private AttendanceService service;

    /** 9:00 in Mexico City. */
    private final Instant nineAm = Instant.parse("2026-04-10T15:00:00Z");
    private final LocalDate workDate = LocalDate.parse("2026-04-10");
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new AttendanceService(userRepository, attendanceRepository, policy);
    }

    @Nested
    class RegisterCheck {

        @BeforeEach
        void userExists() {
            when(userRepository.existsById(userId)).thenReturn(true);
        }

        @Test
        void firstCheckInCreatesWorkday() {
            when(attendanceRepository.findByUserIdAndAttendanceDate(userId, workDate)).thenReturn(Optional.empty());

            CheckResponse response = service.registerCheck(userId, new CheckRequest(CheckType.IN), nineAm);

            ArgumentCaptor<WorkAttendance> saved = ArgumentCaptor.forClass(WorkAttendance.class);
            verify(attendanceRepository).save(saved.capture());
            assertThat(response.success()).isTrue();
            assertThat(response.type()).isEqualTo(1);
            assertThat(saved.getValue().getStatus()).isEqualTo(AttendanceStatus.OPEN);
            assertThat(saved.getValue().getAttendanceDate()).isEqualTo(workDate);
        }

        @Test
        void checkOutWithoutCheckInFails() {
            when(attendanceRepository.findByUserIdAndAttendanceDate(userId, workDate)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.registerCheck(userId, new CheckRequest(CheckType.OUT), nineAm))
                    .isInstanceOf(CheckOutWithoutCheckInException.class);
            verify(attendanceRepository, never()).save(any());
        }

        @Test
        void checkOutClosesExistingWorkday() {
            WorkAttendance open = WorkAttendance.checkIn(userId, nineAm, policy);
            when(attendanceRepository.findByUserIdAndAttendanceDate(userId, workDate)).thenReturn(Optional.of(open));

            Instant fivePm = Instant.parse("2026-04-10T23:00:00Z");
            CheckResponse response = service.registerCheck(userId, new CheckRequest(CheckType.OUT), fivePm);

            assertThat(response.success()).isTrue();
            assertThat(open.getStatus()).isEqualTo(AttendanceStatus.COMPLETE);
            assertThat(open.getCheckOutTime()).isEqualTo(fivePm);
            verify(attendanceRepository).save(open);
        }

        @Test
        void duplicatedCheckOnClosedWorkdayIsIgnored() {
            WorkAttendance closed = WorkAttendance.checkIn(userId, nineAm, policy);
            closed.registerCheck(CheckType.OUT, nineAm.plusSeconds(8 * 3600));
            when(attendanceRepository.findByUserIdAndAttendanceDate(userId, workDate)).thenReturn(Optional.of(closed));

            CheckResponse response = service.registerCheck(userId, new CheckRequest(CheckType.OUT),
                    nineAm.plusSeconds(9 * 3600));

            assertThat(response.success()).isFalse();
            verify(attendanceRepository, never()).save(any());
        }
    }

    @Test
    void unknownUserFails() {
        when(userRepository.existsById(userId)).thenReturn(false);

        assertThatThrownBy(() -> service.registerCheck(userId, new CheckRequest(CheckType.IN), nineAm))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void teamAttendanceReportsEachMemberWithASingleQuery() {
        UUID supervisorId = UUID.randomUUID();
        Instant created = Instant.parse("2026-04-01T00:00:00Z");
        User complete = new User("U1", "Ana", "Uno", "a@mail.com", Role.USER, List.of(Area.IT), supervisorId, created);
        User open = new User("U2", "Beto", "Dos", "b@mail.com", Role.USER, List.of(Area.HR), supervisorId, created);
        User absent = new User("U3", "Caro", "Tres", "c@mail.com", Role.USER, List.of(Area.FINANCE), supervisorId, created);

        WorkAttendance closedDay = WorkAttendance.checkIn(complete.getId(), nineAm, policy);
        closedDay.registerCheck(CheckType.OUT, nineAm.plusSeconds(8 * 3600));
        WorkAttendance openDay = WorkAttendance.checkIn(open.getId(), nineAm, policy);

        when(userRepository.findBySupervisorIdOrderByFirstNameAscLastNameAsc(supervisorId))
                .thenReturn(List.of(complete, open, absent));
        when(attendanceRepository.findByUserIdInAndAttendanceDate(anyCollection(), eq(workDate)))
                .thenReturn(List.of(closedDay, openDay));

        Instant noon = Instant.parse("2026-04-10T18:00:00Z");
        TeamAttendanceResponse response = service.teamAttendance(supervisorId, workDate, noon);

        assertThat(response.users()).extracting(TeamAttendanceResponse.MemberAttendance::attendanceStatus)
                .containsExactly(AttendanceStatus.COMPLETE.code(), AttendanceStatus.OPEN.code(),
                        AttendanceStatus.ABSENT.code());
        assertThat(response.users()).extracting(TeamAttendanceResponse.MemberAttendance::workHours)
                .containsExactly("08:00:00", "03:00:00", "00:00:00");
        verify(attendanceRepository).findByUserIdInAndAttendanceDate(anyCollection(), eq(workDate));
    }
}
