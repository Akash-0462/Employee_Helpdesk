package com.ticket.tracker.dto;

import com.ticket.tracker.entity.Category;

public record CategoryResponse(Long categoryId, String categoryName,
                               Long departmentId, String departmentName, boolean active) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getCategoryId(), c.getCategoryName(),
                c.getDepartment().getDepartmentId(), c.getDepartment().getDepartmentName(), c.isActive());
    }
}
