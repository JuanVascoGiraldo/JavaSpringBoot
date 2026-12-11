package com.juanvasco.cleancash.repository;

import com.juanvasco.cleancash.entity.user.UserEmail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/** User emails. The value is unique and stored in lowercase. */
@Repository
public interface UserEmailRepository extends JpaRepository<UserEmail, UUID> {

    Optional<UserEmail> findByValue(String value);

    boolean existsByValue(String value);

    Optional<UserEmail> findFirstByUserIdAndPrimaryTrue(UUID userId);
}
