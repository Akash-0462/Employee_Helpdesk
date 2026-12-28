package com.ticket.tracker.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssignTicketRequest(@NotNull Long agentId, @Size(max = 300) String note) {
}
