package com.ticket.tracker.repository;

import com.ticket.tracker.entity.Ticket;
import com.ticket.tracker.entity.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    // Fetch the joined rows in the same query so listing a page does not fire N+1 selects.
    @Override
    @EntityGraph(attributePaths = {"createdBy", "category", "department", "assignedTo", "assignedBy"})
    Page<Ticket> findAll(Specification<Ticket> spec, Pageable pageable);

    // Escalation candidates: still waiting for an agent after the cut-off.
    @Query("select t from Ticket t "
            + "where t.assignedTo is null and t.status = :status and t.createdAt <= :cutoff "
            + "order by t.createdAt asc")
    List<Ticket> findUnassignedOlderThan(@Param("status") TicketStatus status,
                                         @Param("cutoff") LocalDateTime cutoff);
}
