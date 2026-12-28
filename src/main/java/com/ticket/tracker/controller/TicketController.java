package com.ticket.tracker.controller;

import com.ticket.tracker.dto.AddCommentRequest;
import com.ticket.tracker.dto.AssignTicketRequest;
import com.ticket.tracker.dto.CommentResponse;
import com.ticket.tracker.dto.CreateTicketRequest;
import com.ticket.tracker.dto.HistoryResponse;
import com.ticket.tracker.dto.PageResponse;
import com.ticket.tracker.dto.TicketResponse;
import com.ticket.tracker.dto.UpdateStatusRequest;
import com.ticket.tracker.entity.Priority;
import com.ticket.tracker.entity.TicketStatus;
import com.ticket.tracker.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Role rules are enforced twice: @PreAuthorize blocks whole endpoints by role,
 * and TicketService checks per-ticket access (owner / assigned agent / HR / admin).
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    // Every role can raise a ticket.
    @PostMapping
    public ResponseEntity<TicketResponse> create(@Valid @RequestBody CreateTicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.create(request));
    }

    // Tickets I raised.
    @GetMapping("/my")
    public PageResponse<TicketResponse> my(@RequestParam(required = false) TicketStatus status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return ticketService.myTickets(status, page, size);
    }

    // Tickets assigned to me.
    @GetMapping("/assigned")
    @PreAuthorize("hasAnyRole('ADMIN','HR','AGENT')")
    public PageResponse<TicketResponse> assigned(@RequestParam(required = false) TicketStatus status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        return ticketService.assignedToMe(status, page, size);
    }

    // HR / Admin dashboard: all tickets with filters.
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public PageResponse<TicketResponse> all(@RequestParam(required = false) TicketStatus status,
                                            @RequestParam(required = false) Priority priority,
                                            @RequestParam(required = false) Long departmentId,
                                            @RequestParam(required = false) Long categoryId,
                                            @RequestParam(required = false) Long assignedTo,
                                            @RequestParam(required = false) Long createdBy,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return ticketService.search(status, priority, departmentId, categoryId, assignedTo, createdBy, page, size);
    }

    // OPEN tickets nobody has picked up after N days (default 3).
    @GetMapping("/escalated")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public List<TicketResponse> escalated(@RequestParam(defaultValue = "3") int days) {
        return ticketService.escalated(days);
    }

    @GetMapping("/{ticketId}")
    public TicketResponse get(@PathVariable Long ticketId) {
        return ticketService.get(ticketId);
    }

    // Assign or reassign an agent.
    @PutMapping("/{ticketId}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public TicketResponse assign(@PathVariable Long ticketId, @Valid @RequestBody AssignTicketRequest request) {
        return ticketService.assign(ticketId, request);
    }

    // Move the ticket through the workflow; the allowed transitions depend on who you are.
    @PatchMapping("/{ticketId}/status")
    public TicketResponse updateStatus(@PathVariable Long ticketId, @Valid @RequestBody UpdateStatusRequest request) {
        return ticketService.updateStatus(ticketId, request);
    }

    @PostMapping("/{ticketId}/comments")
    public ResponseEntity<CommentResponse> addComment(@PathVariable Long ticketId,
                                                      @Valid @RequestBody AddCommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.addComment(ticketId, request.comment()));
    }

    @GetMapping("/{ticketId}/comments")
    public List<CommentResponse> comments(@PathVariable Long ticketId) {
        return ticketService.comments(ticketId);
    }

    @GetMapping("/{ticketId}/history")
    public List<HistoryResponse> history(@PathVariable Long ticketId) {
        return ticketService.history(ticketId);
    }
}
