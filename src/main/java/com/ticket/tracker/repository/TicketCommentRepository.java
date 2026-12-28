package com.ticket.tracker.repository;

import com.ticket.tracker.entity.TicketComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {

    List<TicketComment> findByTicketTicketIdOrderByCreatedAtAscCommentIdAsc(Long ticketId);
}
