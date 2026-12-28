package com.ticket.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RoleRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z_]{2,30}$", message = "must be 2-30 letters or underscores") String roleName,
        @Size(max = 255) String description) {
}
