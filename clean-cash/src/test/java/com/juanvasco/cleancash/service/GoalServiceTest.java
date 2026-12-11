package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.dto.goal.AddPaymentRequest;
import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.goal.Goal;
import com.juanvasco.cleancash.exception.GoalCanNotAddPaymentException;
import com.juanvasco.cleancash.exception.GoalNotFoundException;
import com.juanvasco.cleancash.exception.PaymentNotFoundException;
import com.juanvasco.cleancash.exception.PeriodicGoalNotValidException;
import com.juanvasco.cleancash.repository.GoalRepository;
import com.juanvasco.cleancash.support.FixedTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Goal service")
class GoalServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    @Mock
    private GoalRepository repository;

    private GoalService service() {
        return new GoalService(repository, FixedTime.june15());
    }

    private Goal stored(LocalDate start) {
        Goal goal = new Goal(USER, "Fondo", null, new BigDecimal("1000"), null, null, start, FixedTime.june15().now());
        when(repository.findByIdAndUserIdAndDeletedAtIsNull(goal.getId(), USER)).thenReturn(Optional.of(goal));
        return goal;
    }

    @Test
    @DisplayName("Period and number of payments go together, daily goals are not allowed")
    void periodicRules() {
        assertThatCode(() -> GoalService.validatePeriodic(null, null)).doesNotThrowAnyException();
        assertThatCode(() -> GoalService.validatePeriodic(FinancialPeriod.WEEKLY, 4)).doesNotThrowAnyException();
        assertThatThrownBy(() -> GoalService.validatePeriodic(FinancialPeriod.WEEKLY, null))
                .isInstanceOf(PeriodicGoalNotValidException.class);
        assertThatThrownBy(() -> GoalService.validatePeriodic(null, 3)).isInstanceOf(PeriodicGoalNotValidException.class);
        assertThatThrownBy(() -> GoalService.validatePeriodic(FinancialPeriod.DAILY, 3))
                .isInstanceOf(PeriodicGoalNotValidException.class);
    }

    @Test
    @DisplayName("Payments are only accepted while the goal is in progress")
    void paymentsNeedProgress() {
        Goal future = stored(TODAY.plusDays(1));
        assertThatThrownBy(() -> service().addPayment(USER, new AddPaymentRequest(future.getId(), BigDecimal.TEN)))
                .isInstanceOf(GoalCanNotAddPaymentException.class);

        Goal current = stored(TODAY);
        service().addPayment(USER, new AddPaymentRequest(current.getId(), new BigDecimal("1000")));
        assertThat(current.isCompleted()).isTrue();
        assertThatThrownBy(() -> service().addPayment(USER, new AddPaymentRequest(current.getId(), BigDecimal.ONE)))
                .isInstanceOf(GoalCanNotAddPaymentException.class);
    }

    @Test
    @DisplayName("Deleting a payment on a completed goal raises the error (the Python version returned it)")
    void deletePayment() {
        Goal goal = stored(TODAY.minusDays(1));
        var payment = goal.addPayment(new BigDecimal("1000"), TODAY, FixedTime.june15().now());
        assertThatThrownBy(() -> service().deletePayment(USER, goal.getId(), payment.getId()))
                .isInstanceOf(GoalCanNotAddPaymentException.class);

        Goal open = stored(TODAY.minusDays(1));
        assertThatThrownBy(() -> service().deletePayment(USER, open.getId(), UUID.randomUUID()))
                .isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    @DisplayName("Unknown goals answer GoalNotFound")
    void notFound() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> service().delete(USER, id)).isInstanceOf(GoalNotFoundException.class);
    }

    @Test
    @DisplayName("The response exposes progress and the payments in date order")
    void response() {
        Goal goal = new Goal(USER, "Laptop", "Nueva", new BigDecimal("500"), FinancialPeriod.BIWEEKLY, 4,
                TODAY.minusDays(20), FixedTime.june15().now());
        goal.addPayment(new BigDecimal("500"), TODAY.minusDays(5), FixedTime.june15().now());
        var response = GoalService.toResponse(goal, TODAY);
        assertThat(response.amountToPay()).isEqualByComparingTo("2000");
        assertThat(response.percentageCompleted()).isEqualByComparingTo("25");
        assertThat(response.numberOfPayments()).isEqualTo(4);
        assertThat(response.status()).isEqualTo(Goal.IN_PROGRESS);
        assertThat(response.payments()).hasSize(1);
    }
}
