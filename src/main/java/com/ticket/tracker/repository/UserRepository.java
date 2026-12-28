package com.ticket.tracker.repository;

import com.ticket.tracker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findAllByOrderByName();

    List<User> findByRoleRoleNameAndActiveTrue(String roleName);

    List<User> findByRoleRoleNameAndActiveTrueAndDepartmentDepartmentId(String roleName, Long departmentId);
}
