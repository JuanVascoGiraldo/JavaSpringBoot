package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Transaction")
class TransactionTest {

    private static final Instant NOW = Instant.parse("2026-06-15T18:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private static Transaction create(boolean unique, LocalDate start, LocalDate end) {
        return Transaction.register(UUID.randomUUID(), TransactionType.BILL, 4, new BigDecimal("199"),
                unique ? null : FinancialPeriod.MONTHLY, unique, start, end, "Netflix", null, NOW);
    }

    @Test
    @DisplayName("The subtype depends on uniqueness and end date")
    void subtypes() {
        assertThat(create(true, TODAY, null).getSubtype()).isEqualTo(TransactionSubtype.UNIQUE);
        assertThat(create(false, TODAY, null).getSubtype()).isEqualTo(TransactionSubtype.PERIODIC);
        assertThat(create(false, TODAY, TODAY.plusMonths(3)).getSubtype()).isEqualTo(TransactionSubtype.ESTIMATED);
    }

    @Test
    @DisplayName("Unique movements cannot be updated or finished")
    void uniqueFlags() {
        Transaction t = create(true, TODAY.minusDays(3), null);
        assertThat(t.canBeUpdated(TODAY)).isFalse();
        assertThat(t.canBeFinished(TODAY)).isFalse();
        assertThat(t.getDescription()).isEmpty();
    }

    @Test
    @DisplayName("A periodic movement can be finished only after it started")
    void periodicFlags() {
        Transaction started = create(false, TODAY.minusMonths(1), null);
        assertThat(started.canBeUpdated(TODAY)).isTrue();
        assertThat(started.canBeFinished(TODAY)).isTrue();

        Transaction startsToday = create(false, TODAY, null);
        assertThat(startsToday.canBeFinished(TODAY)).isFalse();

        started.finish(TODAY, NOW);
        assertThat(started.isEnded()).isTrue();
        assertThat(started.canBeUpdated(TODAY)).isFalse();
    }

    @Test
    @DisplayName("Update keeps the period and end date when they are not sent")
    void update() {
        Transaction t = create(false, TODAY.minusMonths(1), null);
        t.update("Netflix Premium", "Plan familiar", 4, new BigDecimal("299"), TODAY.minusMonths(1), null, null, NOW);
        assertThat(t.getFinancialPeriod()).isEqualTo(FinancialPeriod.MONTHLY);
        assertThat(t.getAmount()).isEqualByComparingTo("299");
        assertThat(t.conceptCode()).isEqualTo(4);
    }
}
