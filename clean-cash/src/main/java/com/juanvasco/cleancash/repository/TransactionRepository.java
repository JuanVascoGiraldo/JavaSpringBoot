package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Bills and incomes. Every query skips soft-deleted rows (deleted_at is null)
 * and is scoped to the user, so a user can never read another user's data.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    List<Transaction> findByUserIdAndTypeAndDeletedAtIsNullOrderByStartDateAscCreatedAtAsc(
            UUID userId, TransactionType type);

    Optional<Transaction> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

    /** Active movements imported from one bank statement (used to skip duplicates). */
    List<Transaction> findByUserIdAndGroupIdAndDeletedAtIsNull(UUID userId, String groupId);
}
