package com.ticket.tracker.repository;

import com.ticket.tracker.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoleRepository extends JpaRepository<Role, Long> {

    boolean existsByRoleName(String roleName);

    List<Role> findAllByOrderByRoleName();
}
