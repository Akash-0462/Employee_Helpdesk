package com.ticket.tracker.dto;

import com.ticket.tracker.entity.User;

import java.time.LocalDateTime;

public record UserResponse(Long userId, String name, String email, String role,
                           Long departmentId, String departmentName,
                           boolean active, LocalDateTime createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getUserId(), u.getName(), u.getEmail(), u.getRole().getRoleName(),
                u.getDepartment().getDepartmentId(), u.getDepartment().getDepartmentName(),
                u.isActive(), u.getCreatedAt());
    }
}
