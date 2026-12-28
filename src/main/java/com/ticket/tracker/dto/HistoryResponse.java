package com.ticket.tracker.dto;

import com.ticket.tracker.entity.TicketHistory;
import com.ticket.tracker.entity.TicketStatus;

import java.time.LocalDateTime;

public record HistoryResponse(Long historyId, Long actionById, String actionByName,
                              TicketStatus oldStatus, TicketStatus newStatus,
                              String actionDescription, LocalDateTime createdAt) {

    public static HistoryResponse from(TicketHistory h) {
        return new HistoryResponse(h.getHistoryId(), h.getActionBy().getUserId(), h.getActionBy().getName(),
                h.getOldStatus(), h.getNewStatus(), h.getActionDescription(), h.getCreatedAt());
    }
}
