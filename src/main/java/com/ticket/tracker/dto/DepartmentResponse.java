package com.ticket.tracker.dto;

import com.ticket.tracker.entity.Department;

public record DepartmentResponse(Long departmentId, String departmentName, String description, boolean active) {

    public static DepartmentResponse from(Department d) {
        return new DepartmentResponse(d.getDepartmentId(), d.getDepartmentName(), d.getDescription(), d.isActive());
    }
}
