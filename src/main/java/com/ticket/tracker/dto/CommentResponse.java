package com.ticket.tracker.dto;

import com.ticket.tracker.entity.TicketComment;

import java.time.LocalDateTime;

public record CommentResponse(Long commentId, Long authorId, String authorName, String authorRole,
                              String comment, LocalDateTime createdAt) {

    public static CommentResponse from(TicketComment c) {
        return new CommentResponse(c.getCommentId(), c.getAuthor().getUserId(), c.getAuthor().getName(),
                c.getAuthor().getRole().getRoleName(), c.getCommentText(), c.getCreatedAt());
    }
}
