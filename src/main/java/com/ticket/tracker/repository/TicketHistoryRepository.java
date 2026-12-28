package com.ticket.tracker.repository;

import com.ticket.tracker.entity.TicketHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketHistoryRepository extends JpaRepository<TicketHistory, Long> {

    List<TicketHistory> findByTicketTicketIdOrderByCreatedAtAscHistoryIdAsc(Long ticketId);
}
