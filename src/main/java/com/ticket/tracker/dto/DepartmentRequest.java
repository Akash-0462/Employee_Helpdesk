package com.ticket.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank @Size(max = 100) String departmentName,
        @Size(max = 255) String description,
        Boolean active) {
}
