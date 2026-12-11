package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.user.Session;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** Login sessions referenced by the JWT. */
@Repository
public interface SessionRepository extends JpaRepository<Session, UUID> {

    List<Session> findByUserId(UUID userId);
}
