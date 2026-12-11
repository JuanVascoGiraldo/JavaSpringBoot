package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.dto.transaction.ModifyTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.RegisterTransactionRequest;
import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionSubtype;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import com.juanvasco.cleancash.exception.ConceptIsNotValidException;
import com.juanvasco.cleancash.exception.EndDateNotValidException;
import com.juanvasco.cleancash.exception.InvalidAmountException;
import com.juanvasco.cleancash.exception.NonUniqueNotValidException;
import com.juanvasco.cleancash.exception.TransactionIsEndedException;
import com.juanvasco.cleancash.exception.TransactionNotFoundException;
import com.juanvasco.cleancash.repository.TransactionRepository;
import com.juanvasco.cleancash.support.FixedTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Transaction service")
class TransactionServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    @Mock
    private TransactionRepository repository;

    private TransactionService service() {
        return new TransactionService(repository, FixedTime.june15());
    }

    private static RegisterTransactionRequest request(FinancialPeriod period, Boolean unique, LocalDate end,
                                                      String amount, int concept) {
        return new RegisterTransactionRequest(concept, new BigDecimal(amount), period, TODAY, end, "Renta", unique, null);
    }

    @Test
    @DisplayName("Sending a period makes the movement periodic even if is_unique is true")
    void periodWins() {
        service().register(USER, TransactionType.BILL, request(FinancialPeriod.MONTHLY, true, null, "9000", 2));

        ArgumentCaptor<Transaction> saved = ArgumentCaptor.forClass(Transaction.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getSubtype()).isEqualTo(TransactionSubtype.PERIODIC);
        assertThat(saved.getValue().getFinancialPeriod()).isEqualTo(FinancialPeriod.MONTHLY);
    }

    @Test
    @DisplayName("A unique movement drops the end date")
    void uniqueDropsEndDate() {
        service().register(USER, TransactionType.INCOME, request(null, true, TODAY.plusDays(3), "500", 1));
        ArgumentCaptor<Transaction> saved = ArgumentCaptor.forClass(Transaction.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getEndDate()).isNull();
        assertThat(saved.getValue().getType()).isEqualTo(TransactionType.INCOME);
    }

    @Test
    @DisplayName("Registration rules answer with their error codes")
    void rules() {
        TransactionService service = service();
        assertThatThrownBy(() -> service.register(USER, TransactionType.BILL, request(null, false, null, "10", 0)))
                .isInstanceOf(NonUniqueNotValidException.class);
        assertThatThrownBy(() -> service.register(USER, TransactionType.BILL,
                request(FinancialPeriod.WEEKLY, false, TODAY.minusDays(1), "10", 0)))
                .isInstanceOf(EndDateNotValidException.class);
        assertThatThrownBy(() -> service.register(USER, TransactionType.BILL, request(null, true, null, "0", 0)))
                .isInstanceOf(InvalidAmountException.class);
        assertThatThrownBy(() -> service.register(USER, TransactionType.INCOME, request(null, true, null, "10", 8)))
                .isInstanceOf(ConceptIsNotValidException.class);
        assertThatThrownBy(() -> service.register(USER, TransactionType.BILL, request(null, true, null, "10", 99)))
                .isInstanceOf(ConceptIsNotValidException.class);
    }

    @Test
    @DisplayName("Finishing an ended periodic movement fails; an estimated one can be finished early")
    void finish() {
        Transaction ended = Transaction.register(USER, TransactionType.BILL, 0, BigDecimal.TEN, FinancialPeriod.WEEKLY,
                false, TODAY.minusMonths(1), null, "Gym", null, FixedTime.june15().now());
        ended.finish(TODAY.minusDays(1), FixedTime.june15().now());
        when(repository.findByIdAndUserIdAndDeletedAtIsNull(ended.getId(), USER)).thenReturn(Optional.of(ended));
        assertThatThrownBy(() -> service().finish(USER, TransactionType.BILL, ended.getId()))
                .isInstanceOf(TransactionIsEndedException.class);

        Transaction estimated = Transaction.register(USER, TransactionType.BILL, 0, BigDecimal.TEN,
                FinancialPeriod.MONTHLY, false, TODAY.minusMonths(2), TODAY.plusMonths(2), "Curso", null,
                FixedTime.june15().now());
        when(repository.findByIdAndUserIdAndDeletedAtIsNull(estimated.getId(), USER)).thenReturn(Optional.of(estimated));
        service().finish(USER, TransactionType.BILL, estimated.getId());
        assertThat(estimated.getEndDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("A bill is not found through the income routes")
    void typeIsolation() {
        Transaction bill = Transaction.register(USER, TransactionType.BILL, 0, BigDecimal.TEN, null, true, TODAY,
                null, "Café", null, FixedTime.june15().now());
        when(repository.findByIdAndUserIdAndDeletedAtIsNull(bill.getId(), USER)).thenReturn(Optional.of(bill));
        ModifyTransactionRequest modify = new ModifyTransactionRequest(bill.getId(), "Café", 0, "Mañana", TODAY,
                null, BigDecimal.ONE, null);
        assertThatThrownBy(() -> service().modify(USER, TransactionType.INCOME, modify))
                .isInstanceOf(TransactionNotFoundException.class);
        assertThatThrownBy(() -> service().delete(USER, TransactionType.INCOME, bill.getId()))
                .isInstanceOf(TransactionNotFoundException.class);
    }
}
