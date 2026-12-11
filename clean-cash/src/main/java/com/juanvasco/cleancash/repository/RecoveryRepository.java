package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.user.Recovery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** Password recovery links. */
@Repository
public interface RecoveryRepository extends JpaRepository<Recovery, UUID> {

    List<Recovery> findByUserId(UUID userId);
}
