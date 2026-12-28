package com.ticket.tracker.repository;

import com.ticket.tracker.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByCategoryNameIgnoreCaseAndDepartmentDepartmentId(String categoryName, Long departmentId);

    List<Category> findByActiveTrueOrderByCategoryName();

    List<Category> findByActiveTrueAndDepartmentDepartmentIdOrderByCategoryName(Long departmentId);

    List<Category> findAllByOrderByCategoryName();
}
