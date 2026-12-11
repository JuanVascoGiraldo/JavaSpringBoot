package com.juanvasco.workattendance.repository;

import com.juanvasco.workattendance.entity.user.Role;
import com.juanvasco.workattendance.entity.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Employees. Spring Data derives the SQL from the method names. */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByEmployeeNumber(String employeeNumber);

    List<User> findBySupervisorIdOrderByFirstNameAscLastNameAsc(UUID supervisorId);

    List<User> findByRoleOrderByFirstNameAscLastNameAsc(Role role);
}
