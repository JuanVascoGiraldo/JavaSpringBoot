package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.goal.Goal;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Savings goals. {@code @EntityGraph} loads each goal with its payments in a single query
 * (avoids one extra query per goal).
 */
@Repository
public interface GoalRepository extends JpaRepository<Goal, UUID> {

    /** Goals with their payments in a single query (no N+1). */
    @EntityGraph(attributePaths = "payments")
    List<Goal> findByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(UUID userId);

    @EntityGraph(attributePaths = "payments")
    Optional<Goal> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
