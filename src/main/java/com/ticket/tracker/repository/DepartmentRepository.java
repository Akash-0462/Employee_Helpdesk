package com.ticket.tracker.repository;

import com.ticket.tracker.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByDepartmentNameIgnoreCase(String departmentName);

    List<Department> findByActiveTrueOrderByDepartmentName();

    List<Department> findAllByOrderByDepartmentName();
}
