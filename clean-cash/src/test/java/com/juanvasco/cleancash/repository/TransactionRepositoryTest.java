package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.goal.Goal;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import com.juanvasco.cleancash.entity.user.Genre;
import com.juanvasco.cleancash.entity.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Repository queries over the Flyway schema (H2 in PostgreSQL mode). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@DisplayName("Repositories")
class TransactionRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-06-15T18:00:00Z");
    private UUID user;

    @Autowired
    private TransactionRepository transactions;
    @Autowired
    private GoalRepository goals;
    @Autowired
    private TestEntityManager em;

    @org.junit.jupiter.api.BeforeEach
    void user() {
        user = newUser("ana");
    }

    private UUID newUser(String username) {
        User user = new User("Ana", "López", username, "hash", LocalDate.of(1998, 4, 12), Genre.FEMALE, NOW);
        em.persist(user);
        return user.getId();
    }

    private Transaction bill(String title, LocalDate date, String group) {
        return group == null
                ? Transaction.register(user, TransactionType.BILL, 0, BigDecimal.TEN, null, true, date, null, title, null, NOW)
                : Transaction.imported(user, TransactionType.BILL, 0, BigDecimal.TEN, date, title, "desc", group, NOW);
    }

    @Test
    @DisplayName("Listing filters by user, type and soft delete, ordered by start date")
    void listing() {
        Transaction later = transactions.save(bill("Después", LocalDate.of(2026, 6, 10), null));
        transactions.save(bill("Antes", LocalDate.of(2026, 6, 1), null));
        Transaction deleted = transactions.save(bill("Borrado", LocalDate.of(2026, 6, 5), null));
        deleted.delete(NOW);
        transactions.save(Transaction.register(newUser("otro"), TransactionType.BILL, 0, BigDecimal.ONE, null, true,
                LocalDate.of(2026, 6, 2), null, "Otro usuario", null, NOW));
        em.flush();
        em.clear();

        assertThat(transactions.findByUserIdAndTypeAndDeletedAtIsNullOrderByStartDateAscCreatedAtAsc(user, TransactionType.BILL))
                .extracting(Transaction::getTitle).containsExactly("Antes", "Después");
        assertThat(transactions.findByUserIdAndTypeAndDeletedAtIsNullOrderByStartDateAscCreatedAtAsc(user, TransactionType.INCOME))
                .isEmpty();
        assertThat(transactions.findByIdAndUserIdAndDeletedAtIsNull(later.getId(), UUID.randomUUID())).isEmpty();
        assertThat(transactions.findByIdAndUserIdAndDeletedAtIsNull(deleted.getId(), user)).isEmpty();
    }

    @Test
    @DisplayName("Imported movements are found by statement group")
    void groups() {
        String group = "b".repeat(64);
        transactions.save(bill("Uno", LocalDate.of(2026, 6, 1), group));
        transactions.save(bill("Dos", LocalDate.of(2026, 6, 2), group));
        transactions.save(bill("Otro", LocalDate.of(2026, 6, 2), "c".repeat(64)));
        em.flush();

        assertThat(transactions.findByUserIdAndGroupIdAndDeletedAtIsNull(user, group)).hasSize(2);
    }

    @Test
    @DisplayName("Goals are loaded with their payments")
    void goalsWithPayments() {
        Goal goal = new Goal(user, "Fondo", null, new BigDecimal("100"), null, null, LocalDate.of(2026, 6, 1), NOW);
        goal.addPayment(new BigDecimal("40"), LocalDate.of(2026, 6, 2), NOW);
        goal.addPayment(new BigDecimal("10"), LocalDate.of(2026, 6, 3), NOW);
        goals.save(goal);
        em.flush();
        em.clear();

        Goal loaded = goals.findByIdAndUserIdAndDeletedAtIsNull(goal.getId(), user).orElseThrow();
        assertThat(loaded.getAmountPaid()).isEqualByComparingTo("50");
        assertThat(goals.findByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(user)).hasSize(1);
    }
}
