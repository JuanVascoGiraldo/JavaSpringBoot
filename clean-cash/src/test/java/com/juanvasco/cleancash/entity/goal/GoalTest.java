package com.juanvasco.cleancash.entity.goal;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Savings goal")
class GoalTest {

    private static final Instant NOW = Instant.parse("2026-06-15T18:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private static Goal periodic() {
        return new Goal(UUID.randomUUID(), "Laptop", null, new BigDecimal("1000"), FinancialPeriod.MONTHLY, 3,
                TODAY.minusDays(1), NOW);
    }

    @Test
    @DisplayName("A periodic goal targets amount x number of payments")
    void periodicTarget() {
        Goal goal = periodic();
        assertThat(goal.getType()).isEqualTo(GoalType.PERIODIC_AMOUNT);
        assertThat(goal.getGoalAmount()).isEqualByComparingTo("3000");
        assertThat(goal.getDescription()).isEmpty();
        assertThat(goal.status(TODAY)).isEqualTo(Goal.IN_PROGRESS);
    }

    @Test
    @DisplayName("Payments update the progress and reaching the target ends the goal")
    void payments() {
        Goal goal = periodic();
        goal.addPayment(new BigDecimal("1000"), TODAY, NOW);
        assertThat(goal.getPercentageCompleted()).isEqualByComparingTo("33.33");
        assertThat(goal.getAmountRemaining()).isEqualByComparingTo("2000");

        goal.addPayment(new BigDecimal("2000"), TODAY, NOW);
        assertThat(goal.isCompleted()).isTrue();
        assertThat(goal.getEndDate()).isEqualTo(TODAY);
        assertThat(goal.status(TODAY)).isEqualTo(Goal.COMPLETED);
    }

    @Test
    @DisplayName("Deleted payments do not count")
    void deletedPayments() {
        Goal goal = periodic();
        GoalPayment payment = goal.addPayment(new BigDecimal("500"), TODAY, NOW);
        payment.delete(NOW);
        assertThat(goal.getAmountPaid()).isEqualByComparingTo("0");
        assertThat(goal.findPayment(payment.getId())).isEmpty();
        assertThat(goal.getNumberOfPaymentsCompleted()).isZero();
    }

    @Test
    @DisplayName("A goal that starts in the future is not started yet")
    void futureGoal() {
        Goal goal = new Goal(UUID.randomUUID(), "Viaje", "Playa", new BigDecimal("800"), null, null,
                TODAY.plusDays(3), NOW);
        assertThat(goal.getType()).isEqualTo(GoalType.SPECIFIC_AMOUNT);
        assertThat(goal.status(TODAY)).isEqualTo(Goal.NOT_STARTED);
    }
}
