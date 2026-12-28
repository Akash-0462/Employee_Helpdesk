package com.ticket.tracker.dto;

import com.ticket.tracker.entity.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateStatusRequest(@NotNull TicketStatus status, @Size(max = 2000) String comment) {
}
