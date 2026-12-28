package com.ticket.tracker.dto;

import jakarta.validation.constraints.Size;

public record RoleUpdateRequest(@Size(max = 255) String description, Boolean active) {
}
