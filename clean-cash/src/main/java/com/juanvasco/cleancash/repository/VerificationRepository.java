package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.user.Verification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** Email verification codes, newest first. */
@Repository
public interface VerificationRepository extends JpaRepository<Verification, UUID> {

    List<Verification> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
