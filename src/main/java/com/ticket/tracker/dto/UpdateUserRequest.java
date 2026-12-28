package com.ticket.tracker.dto;

import jakarta.validation.constraints.Size;

/** Every field is optional; only the ones that are sent are changed. */
public record UpdateUserRequest(
        @Size(max = 100) String name,
        @Size(min = 8, max = 72) String password,
        Long roleId,
        Long departmentId,
        Boolean active) {
}
