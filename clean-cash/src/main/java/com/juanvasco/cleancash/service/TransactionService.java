package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.transaction.ModifyTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.RegisterTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.TransactionResponse;
import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.juanvasco.cleancash.entity.transaction.BillConcept;
import com.juanvasco.cleancash.entity.transaction.IncomeConcept;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import com.juanvasco.cleancash.exception.ConceptIsNotValidException;
import com.juanvasco.cleancash.exception.EndDateNotValidException;
import com.juanvasco.cleancash.exception.InvalidAmountException;
import com.juanvasco.cleancash.exception.NonUniqueNotValidException;
import com.juanvasco.cleancash.exception.StartDateNotValidException;
import com.juanvasco.cleancash.exception.TransactionIsEndedException;
import com.juanvasco.cleancash.exception.TransactionNotFoundException;
import com.juanvasco.cleancash.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Bills and incomes: unique, periodic (no end date) or estimated (periodic with an end date). */
@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository transactions;
    private final TimeProvider time;

    public TransactionService(TransactionRepository transactions, TimeProvider time) {
        this.transactions = transactions;
        this.time = time;
    }

    @Transactional
    public UUID register(UUID userId, TransactionType type, RegisterTransactionRequest request) {
        boolean unique = Boolean.TRUE.equals(request.isUnique());
        if (!unique && request.period() == null) {
            throw new NonUniqueNotValidException();
        }
        if (request.endDate() != null && !unique && request.startDate().isAfter(request.endDate())) {
            throw new EndDateNotValidException();
        }
        if (request.amount().signum() <= 0) {
            throw new InvalidAmountException();
        }
        int concept = requireConcept(type, request.concept());
        // Sending a period makes the movement recurring
        if (request.period() != null) {
            unique = false;
        }
        Transaction transaction = Transaction.register(userId, type, concept, request.amount(),
                unique ? null : request.period(), unique, request.startDate(),
                unique ? null : request.endDate(), request.title(), request.description(), time.now());
        transactions.save(transaction);
        log.info("Transaction {} ({}) added to user {}", transaction.getId(), type, userId);
        return transaction.getId();
    }

    @Transactional
    public void modify(UUID userId, TransactionType type, ModifyTransactionRequest request) {
        if (request.endDate() != null && request.startDate().isAfter(request.endDate())) {
            throw new StartDateNotValidException();
        }
        if (request.amount().signum() < 0) {
            throw new InvalidAmountException();
        }
        Transaction transaction = find(userId, type, request.transactionId());
        int concept = requireConcept(transaction.getType(), request.concept());
        transaction.update(request.title(), request.description(), concept, request.amount(),
                request.startDate(), request.period(), request.endDate(), time.now());
        log.info("Transaction {} modified", transaction.getId());
    }

    /** Ends a recurring movement today. */
    @Transactional
    public void finish(UUID userId, TransactionType type, UUID transactionId) {
        Transaction transaction = find(userId, type, transactionId);
        if (transaction.isEnded() && !transaction.isEstimated()) {
            throw new TransactionIsEndedException();
        }
        LocalDate today = time.today();
        if (today.isBefore(transaction.getStartDate())) {
            throw new EndDateNotValidException();
        }
        transaction.finish(today, time.now());
        log.info("Transaction {} finished", transactionId);
    }

    /** Soft delete: the row stays in the database with deleted_at. */
    @Transactional
    public void delete(UUID userId, TransactionType type, UUID transactionId) {
        Transaction transaction = find(userId, type, transactionId);
        transaction.delete(time.now());
        log.info("Transaction {} deleted", transactionId);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(UUID userId, TransactionType type) {
        LocalDate today = time.today();
        return transactions.findByUserIdAndTypeAndDeletedAtIsNullOrderByStartDateAscCreatedAtAsc(userId, type)
                .stream()
                .map(t -> toResponse(t, today))
                .toList();
    }

    static TransactionResponse toResponse(Transaction t, LocalDate today) {
        return new TransactionResponse(t.getId(), t.conceptCode(), t.getAmount(), t.getFinancialPeriod(),
                t.getStartDate(), t.getEndDate(), t.getTitle(), t.isUnique(), t.getDescription(),
                t.getSubtype(), t.canBeUpdated(today), t.canBeFinished(today));
    }

    /** Bills can only be changed through the bill routes and incomes through the income routes. */
    private Transaction find(UUID userId, TransactionType type, UUID transactionId) {
        return transactions.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
                .filter(t -> t.getType() == type)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
    }

    /** Valid category for the type. GOAL_PAYMENT (99) is reserved for reports. */
    static int requireConcept(TransactionType type, Integer concept) {
        boolean valid = concept != null && (type == TransactionType.INCOME
                ? CodedEnum.find(IncomeConcept.class, concept).filter(c -> c != IncomeConcept.GOAL_PAYMENT).isPresent()
                : CodedEnum.find(BillConcept.class, concept).filter(c -> c != BillConcept.GOAL_PAYMENT).isPresent());
        if (!valid) {
            throw new ConceptIsNotValidException(type.name());
        }
        return concept;
    }
}
