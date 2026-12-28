package com.ticket.tracker.dto;

import com.ticket.tracker.entity.Role;

public record RoleResponse(Long roleId, String roleName, String description, boolean active) {

    public static RoleResponse from(Role r) {
        return new RoleResponse(r.getRoleId(), r.getRoleName(), r.getDescription(), r.isActive());
    }
}
