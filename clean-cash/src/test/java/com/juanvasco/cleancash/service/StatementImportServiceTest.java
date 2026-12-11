package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.dto.transaction.ImportMovementRequest;
import com.juanvasco.cleancash.dto.transaction.ImportMovementsRequest;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import com.juanvasco.cleancash.exception.ImportLimitExceededException;
import com.juanvasco.cleancash.exception.StatementNotReadableException;
import com.juanvasco.cleancash.exception.StatementTooLargeException;
import com.juanvasco.cleancash.repository.TransactionRepository;
import com.juanvasco.cleancash.service.statement.StatementParser;
import com.juanvasco.cleancash.support.FixedTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Statement import service")
class StatementImportServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final String GROUP = "a".repeat(64);

    @Mock
    private StatementParser parser;
    @Mock
    private TransactionRepository transactions;

    private StatementImportService service() {
        return new StatementImportService(parser, transactions, FixedTime.june15());
    }

    private static ImportMovementRequest movement(String description) {
        return new ImportMovementRequest(LocalDate.of(2026, 6, 1), "Compra", description, new BigDecimal("80"),
                TransactionType.BILL, 0);
    }

    @Test
    @DisplayName("Base64 and data URLs are decoded; non PDF or too large files are rejected")
    void decode() {
        String pdf = Base64.getEncoder().encodeToString("%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        assertThat(StatementImportService.decode(pdf)).startsWith((byte) '%');
        assertThat(StatementImportService.decode("data:application/pdf;base64," + pdf)).hasSize(8);
        assertThatThrownBy(() -> StatementImportService.decode("@@@")).isInstanceOf(StatementNotReadableException.class);
        assertThatThrownBy(() -> StatementImportService.decode(Base64.getEncoder().encodeToString(new byte[2])))
                .isInstanceOf(StatementNotReadableException.class);
        byte[] big = new byte[StatementImportService.MAX_PDF_BYTES + 1];
        assertThatThrownBy(() -> StatementImportService.decode(Base64.getEncoder().encodeToString(big)))
                .isInstanceOf(StatementTooLargeException.class);
        verifyNoInteractions(parser);
    }

    @Test
    @DisplayName("The group id is the SHA-256 of the file")
    void groupId() {
        assertThat(StatementImportService.groupId("abc".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    @DisplayName("Movements already imported from the same statement are skipped")
    @SuppressWarnings("unchecked")
    void skipsDuplicates() {
        Transaction existing = Transaction.imported(USER, TransactionType.BILL, 0, new BigDecimal("80.00"),
                LocalDate.of(2026, 6, 1), "Compra", "OXXO centro", GROUP, FixedTime.june15().now());
        when(transactions.findByUserIdAndGroupIdAndDeletedAtIsNull(USER, GROUP)).thenReturn(List.of(existing));

        var response = service().importMovements(USER,
                new ImportMovementsRequest(GROUP, List.of(movement("oxxo  CENTRO"), movement("Farmacia"))));

        assertThat(response.imported()).isEqualTo(1);
        assertThat(response.skipped()).isEqualTo(1);
        ArgumentCaptor<List<Transaction>> saved = ArgumentCaptor.forClass(List.class);
        verify(transactions).saveAll(saved.capture());
        assertThat(saved.getValue()).singleElement().satisfies(t -> {
            assertThat(t.getGroupId()).isEqualTo(GROUP);
            assertThat(t.isUnique()).isTrue();
        });
    }

    @Test
    @DisplayName("More than 300 movements are refused")
    void limit() {
        List<ImportMovementRequest> many = Collections.nCopies(301, movement("Compra"));
        assertThatThrownBy(() -> service().importMovements(USER, new ImportMovementsRequest(null, many)))
                .isInstanceOf(ImportLimitExceededException.class);
        verify(transactions, org.mockito.Mockito.never()).saveAll(any());
    }
}
