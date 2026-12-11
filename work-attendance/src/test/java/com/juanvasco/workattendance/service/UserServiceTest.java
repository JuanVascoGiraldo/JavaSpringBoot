package com.juanvasco.workattendance.service;

import com.juanvasco.workattendance.dto.request.CreateUserRequest;
import com.juanvasco.workattendance.dto.request.LoginRequest;
import com.juanvasco.workattendance.dto.request.UpdateUserRequest;
import com.juanvasco.workattendance.dto.response.UserDetailResponse;
import com.juanvasco.workattendance.dto.response.UserIdResponse;
import com.juanvasco.workattendance.entity.attendance.AttendanceStatus;
import com.juanvasco.workattendance.entity.attendance.WorkAttendance;
import com.juanvasco.workattendance.entity.user.Area;
import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.entity.user.User;
import com.juanvasco.workattendance.exception.EmailAlreadyExistsException;
import com.juanvasco.workattendance.exception.EmployeeNumberAlreadyExistsException;
import com.juanvasco.workattendance.exception.InvalidEmployeeNumberException;
import com.juanvasco.workattendance.exception.SupervisorNotFoundException;
import com.juanvasco.workattendance.repository.UserRepository;
import com.juanvasco.workattendance.repository.WorkAttendanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private WorkAttendanceRepository attendanceRepository;

    private final Instant now = Instant.parse("2026-04-10T15:00:00Z");
    private final AttendancePolicy policy = AttendancePolicy.defaults();
    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, attendanceRepository, policy, Clock.fixed(now, ZoneOffset.UTC));
    }

    private User user(String number, String email, Role role) {
        return new User(number, "Nombre", "Apellido", email, role, List.of(Area.HR), null, now);
    }

    @Nested
    class Create {

        private CreateUserRequest request(UUID supervisorId) {
            return new CreateUserRequest("Ana", "López", "Ana@Mail.com", "U100", Role.USER, List.of(Area.IT), supervisorId);
        }

        @Test
        void createsActiveUserWithNormalizedEmail() {
            when(userRepository.findByEmail("ana@mail.com")).thenReturn(Optional.empty());
            when(userRepository.findByEmployeeNumber("U100")).thenReturn(Optional.empty());

            UserIdResponse response = service.create(request(null));

            ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(saved.capture());
            assertThat(response.success()).isTrue();
            assertThat(response.userId()).isEqualTo(saved.getValue().getId());
            assertThat(saved.getValue().getEmail()).isEqualTo("ana@mail.com");
            assertThat(saved.getValue().isActive()).isTrue();
            assertThat(saved.getValue().getCreatedAt()).isEqualTo(now);
        }

        @Test
        void rejectsDuplicatedEmail() {
            when(userRepository.findByEmail("ana@mail.com")).thenReturn(Optional.of(user("X1", "ana@mail.com", Role.USER)));

            assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(EmailAlreadyExistsException.class);
            verify(userRepository, never()).save(any());
        }

        @Test
        void rejectsDuplicatedEmployeeNumber() {
            when(userRepository.findByEmail("ana@mail.com")).thenReturn(Optional.empty());
            when(userRepository.findByEmployeeNumber("U100")).thenReturn(Optional.of(user("U100", "otro@mail.com", Role.USER)));

            assertThatThrownBy(() -> service.create(request(null)))
                    .isInstanceOf(EmployeeNumberAlreadyExistsException.class);
        }

        @Test
        void rejectsSupervisorThatIsARegularUser() {
            User regular = user("U200", "no@mail.com", Role.USER);
            when(userRepository.findByEmail("ana@mail.com")).thenReturn(Optional.empty());
            when(userRepository.findByEmployeeNumber("U100")).thenReturn(Optional.empty());
            when(userRepository.findById(regular.getId())).thenReturn(Optional.of(regular));

            assertThatThrownBy(() -> service.create(request(regular.getId())))
                    .isInstanceOf(SupervisorNotFoundException.class);
            verify(userRepository, never()).save(any());
        }
    }

    @Nested
    class Update {

        @Test
        void changesOnlyProvidedFields() {
            User existing = user("U100", "ana@mail.com", Role.USER);
            User supervisor = user("S100", "jefe@mail.com", Role.SUPERVISOR);
            when(userRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
            when(userRepository.findById(supervisor.getId())).thenReturn(Optional.of(supervisor));

            service.update(existing.getId(), new UpdateUserRequest("Ana María", null, null, null, null,
                    List.of(Area.FINANCE), supervisor.getId(), false));

            assertThat(existing.getFirstName()).isEqualTo("Ana María");
            assertThat(existing.getLastName()).isEqualTo("Apellido");
            assertThat(existing.getAreas()).containsExactly(Area.FINANCE);
            assertThat(existing.getSupervisorId()).isEqualTo(supervisor.getId());
            assertThat(existing.isActive()).isFalse();
            assertThat(existing.getUpdatedAt()).isEqualTo(now);
        }

        @Test
        void rejectsEmailOfAnotherUser() {
            User existing = user("U100", "ana@mail.com", Role.USER);
            User other = user("U200", "otro@mail.com", Role.USER);
            when(userRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
            when(userRepository.findByEmail("otro@mail.com")).thenReturn(Optional.of(other));

            assertThatThrownBy(() -> service.update(existing.getId(),
                    new UpdateUserRequest(null, null, "otro@mail.com", null, null, null, null, null)))
                    .isInstanceOf(EmailAlreadyExistsException.class);
            assertThat(existing.getEmail()).isEqualTo("ana@mail.com");
        }
    }

    @Test
    void loginFailsWithWrongEmployeeNumber() {
        when(userRepository.findByEmail("ana@mail.com")).thenReturn(Optional.of(user("U100", "ana@mail.com", Role.USER)));

        assertThatThrownBy(() -> service.login(new LoginRequest("ana@mail.com", "U999")))
                .isInstanceOf(InvalidEmployeeNumberException.class);
    }

    @Test
    void detailWithoutAttendanceTodayIsAbsent() {
        User existing = user("U100", "ana@mail.com", Role.USER);
        when(userRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(attendanceRepository.findByUserIdAndAttendanceDate(existing.getId(), LocalDate.parse("2026-04-10")))
                .thenReturn(Optional.empty());

        UserDetailResponse detail = service.getDetail(existing.getId(), now);

        assertThat(detail.user().attendanceStatus()).isEqualTo(AttendanceStatus.ABSENT.code());
        assertThat(detail.user().workHours()).isEqualTo("00:00:00");
    }

    @Test
    void detailWithOpenWorkdayCountsHoursUntilNow() {
        User existing = user("U100", "ana@mail.com", Role.USER);
        WorkAttendance today = WorkAttendance.checkIn(existing.getId(), now, policy);
        when(userRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(attendanceRepository.findByUserIdAndAttendanceDate(existing.getId(), LocalDate.parse("2026-04-10")))
                .thenReturn(Optional.of(today));

        UserDetailResponse detail = service.getDetail(existing.getId(), now.plusSeconds(2 * 3600 + 90));

        assertThat(detail.user().attendanceStatus()).isEqualTo(AttendanceStatus.OPEN.code());
        assertThat(detail.user().workHours()).isEqualTo("02:01:30");
    }
}
