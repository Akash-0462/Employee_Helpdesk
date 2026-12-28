package com.ticket.tracker.dto;

import com.ticket.tracker.entity.Priority;
import com.ticket.tracker.entity.Ticket;
import com.ticket.tracker.entity.TicketStatus;

import java.time.LocalDateTime;

public record TicketResponse(Long ticketId, String ticketNumber, String subject, String description,
                             Priority priority, TicketStatus status,
                             Long categoryId, String categoryName,
                             Long departmentId, String departmentName,
                             UserSummary createdBy, UserSummary assignedTo, UserSummary assignedBy,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static TicketResponse from(Ticket t) {
        return new TicketResponse(t.getTicketId(), t.getTicketNumber(), t.getSubject(), t.getDescription(),
                t.getPriority(), t.getStatus(),
                t.getCategory().getCategoryId(), t.getCategory().getCategoryName(),
                t.getDepartment().getDepartmentId(), t.getDepartment().getDepartmentName(),
                UserSummary.from(t.getCreatedBy()), UserSummary.from(t.getAssignedTo()),
                UserSummary.from(t.getAssignedBy()),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
