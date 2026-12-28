package com.ticket.tracker.service;

import com.ticket.tracker.dto.AssignTicketRequest;
import com.ticket.tracker.dto.CommentResponse;
import com.ticket.tracker.dto.CreateTicketRequest;
import com.ticket.tracker.dto.HistoryResponse;
import com.ticket.tracker.dto.PageResponse;
import com.ticket.tracker.dto.TicketResponse;
import com.ticket.tracker.dto.UpdateStatusRequest;
import com.ticket.tracker.entity.Category;
import com.ticket.tracker.entity.Priority;
import com.ticket.tracker.entity.Ticket;
import com.ticket.tracker.entity.TicketComment;
import com.ticket.tracker.entity.TicketHistory;
import com.ticket.tracker.entity.TicketStatus;
import com.ticket.tracker.entity.User;
import com.ticket.tracker.exception.BadRequestException;
import com.ticket.tracker.exception.ForbiddenException;
import com.ticket.tracker.exception.ResourceNotFoundException;
import com.ticket.tracker.exception.UnauthorizedException;
import com.ticket.tracker.repository.CategoryRepository;
import com.ticket.tracker.repository.TicketCommentRepository;
import com.ticket.tracker.repository.TicketHistoryRepository;
import com.ticket.tracker.repository.TicketRepository;
import com.ticket.tracker.repository.UserRepository;
import com.ticket.tracker.security.AuthUser;
import com.ticket.tracker.security.CurrentUser;
import com.ticket.tracker.security.RoleNames;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ticket.tracker.entity.TicketStatus.ASSIGNED;
import static com.ticket.tracker.entity.TicketStatus.CLOSED;
import static com.ticket.tracker.entity.TicketStatus.IN_PROGRESS;
import static com.ticket.tracker.entity.TicketStatus.OPEN;
import static com.ticket.tracker.entity.TicketStatus.PENDING_EMPLOYEE;
import static com.ticket.tracker.entity.TicketStatus.RESOLVED;

/**
 * All ticket business rules live here: creation and routing, assignment, the status workflow,
 * comments and history. Every state change writes a ticket_history row in the same transaction.
 */
@Service
@Transactional
public class TicketService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int HISTORY_TEXT_LIMIT = 500;

    /** Who is acting on a ticket, used by the status workflow below. */
    private enum Actor {
        STAFF,     // ADMIN/HR, or the AGENT the ticket is assigned to
        ADMIN_HR,  // ADMIN or HR only
        OWNER      // the employee who raised the ticket
    }

    private record Edge(TicketStatus from, TicketStatus to) {
    }

    /**
     * The complete status workflow. Anything not listed here is rejected.
     * (OPEN -> ASSIGNED happens only through the assign endpoint.)
     */
    private static final Map<Edge, Set<Actor>> WORKFLOW = Map.of(
            new Edge(ASSIGNED, IN_PROGRESS), Set.of(Actor.STAFF),
            new Edge(IN_PROGRESS, PENDING_EMPLOYEE), Set.of(Actor.STAFF),
            new Edge(IN_PROGRESS, RESOLVED), Set.of(Actor.STAFF),
            new Edge(PENDING_EMPLOYEE, IN_PROGRESS), Set.of(Actor.STAFF, Actor.OWNER),
            new Edge(RESOLVED, CLOSED), Set.of(Actor.ADMIN_HR, Actor.OWNER),
            new Edge(RESOLVED, IN_PROGRESS), Set.of(Actor.ADMIN_HR, Actor.OWNER) // employee rejects the resolution
    );

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository historyRepository;
    private final TicketCommentRepository commentRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public TicketService(TicketRepository ticketRepository,
                         TicketHistoryRepository historyRepository,
                         TicketCommentRepository commentRepository,
                         CategoryRepository categoryRepository,
                         UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.historyRepository = historyRepository;
        this.commentRepository = commentRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    // ------------------------------------------------------------------ create

    public TicketResponse create(CreateTicketRequest request) {
        User me = currentUser();

        Category category = categoryRepository.findById(request.categoryId())
                .filter(Category::isActive)
                .orElseThrow(() -> new BadRequestException("Invalid or inactive category"));

        Ticket ticket = new Ticket();
        ticket.setCreatedBy(me);
        ticket.setCategory(category);
        ticket.setDepartment(category.getDepartment()); // automatic department routing
        ticket.setSubject(request.subject().trim());
        ticket.setDescription(request.description().trim());
        ticket.setPriority(request.priority() == null ? Priority.MEDIUM : request.priority());
        ticket.setStatus(OPEN);                          // assigned_to / assigned_by stay NULL

        ticket = ticketRepository.save(ticket);
        ticket.setTicketNumber(String.format("TKT-%04d", ticket.getTicketId()));

        addHistory(ticket, me, null, OPEN, "Ticket created by " + me.getName());
        addHistory(ticket, me, OPEN, OPEN,
                "Department identified: " + ticket.getDepartment().getDepartmentName());

        return TicketResponse.from(ticket);
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> myTickets(TicketStatus status, int page, int size) {
        Long me = CurrentUser.get().id();
        Specification<Ticket> spec = (root, query, cb) -> cb.equal(root.get("createdBy").get("userId"), me);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return query(spec, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> assignedToMe(TicketStatus status, int page, int size) {
        Long me = CurrentUser.get().id();
        Specification<Ticket> spec = (root, query, cb) -> cb.equal(root.get("assignedTo").get("userId"), me);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return query(spec, page, size);
    }

    /** ADMIN / HR view of every ticket, with optional filters. */
    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> search(TicketStatus status, Priority priority, Long departmentId,
                                               Long categoryId, Long assignedTo, Long createdBy,
                                               int page, int size) {
        Specification<Ticket> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (departmentId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("department").get("departmentId"), departmentId));
        }
        if (categoryId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category").get("categoryId"), categoryId));
        }
        if (assignedTo != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("assignedTo").get("userId"), assignedTo));
        }
        if (createdBy != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("createdBy").get("userId"), createdBy));
        }
        return query(spec, page, size);
    }

    /** Tickets still OPEN and unassigned after {@code days} days. */
    @Transactional(readOnly = true)
    public List<TicketResponse> escalated(int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(days, 1));
        return ticketRepository.findUnassignedOlderThan(OPEN, cutoff).stream()
                .map(TicketResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketResponse get(Long ticketId) {
        return TicketResponse.from(loadViewable(ticketId));
    }

    @Transactional(readOnly = true)
    public List<HistoryResponse> history(Long ticketId) {
        loadViewable(ticketId);
        return historyRepository.findByTicketTicketIdOrderByCreatedAtAscHistoryIdAsc(ticketId).stream()
                .map(HistoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(Long ticketId) {
        loadViewable(ticketId);
        return commentRepository.findByTicketTicketIdOrderByCreatedAtAscCommentIdAsc(ticketId).stream()
                .map(CommentResponse::from)
                .toList();
    }

    // ------------------------------------------------------------------ assign / reassign (ADMIN, HR)

    public TicketResponse assign(Long ticketId, AssignTicketRequest request) {
        User me = currentUser();
        Ticket ticket = find(ticketId);

        if (ticket.getStatus() == RESOLVED || ticket.getStatus() == CLOSED) {
            throw new BadRequestException("A " + ticket.getStatus() + " ticket cannot be assigned");
        }

        User agent = userRepository.findById(request.agentId())
                .orElseThrow(() -> new ResourceNotFoundException("User " + request.agentId() + " not found"));

        if (!agent.isActive() || !RoleNames.AGENT.equals(agent.getRole().getRoleName())) {
            throw new BadRequestException("The selected user is not an active AGENT");
        }
        if (!agent.getDepartment().getDepartmentId().equals(ticket.getDepartment().getDepartmentId())) {
            throw new BadRequestException("Agent " + agent.getName() + " belongs to "
                    + agent.getDepartment().getDepartmentName() + ", but this ticket is for "
                    + ticket.getDepartment().getDepartmentName());
        }

        User previous = ticket.getAssignedTo();
        if (previous != null && previous.getUserId().equals(agent.getUserId())) {
            throw new BadRequestException("Ticket is already assigned to " + agent.getName());
        }

        TicketStatus oldStatus = ticket.getStatus();
        ticket.setAssignedTo(agent);
        ticket.setAssignedBy(me);
        if (oldStatus == OPEN) {
            ticket.setStatus(ASSIGNED);
        }

        String description = previous == null
                ? "Ticket assigned to " + agent.getName() + " by " + me.getName()
                : "Ticket reassigned from " + previous.getName() + " to " + agent.getName() + " by " + me.getName();
        if (request.note() != null && !request.note().isBlank()) {
            description += ". Note: " + request.note().trim();
        }
        addHistory(ticket, me, oldStatus, ticket.getStatus(), description);

        return TicketResponse.from(ticket);
    }

    // ------------------------------------------------------------------ status workflow

    public TicketResponse updateStatus(Long ticketId, UpdateStatusRequest request) {
        AuthUser auth = CurrentUser.get();
        User me = currentUser();
        Ticket ticket = loadViewable(ticketId);

        TicketStatus from = ticket.getStatus();
        TicketStatus to = request.status();

        if (from == to) {
            throw new BadRequestException("Ticket is already " + from);
        }
        Set<Actor> allowedActors = WORKFLOW.get(new Edge(from, to));
        if (allowedActors == null) {
            String hint = to == ASSIGNED ? " (use the assign endpoint to assign a ticket)" : "";
            throw new BadRequestException("Status cannot change from " + from + " to " + to + hint);
        }
        if (Collections.disjoint(allowedActors, actorsOf(auth, ticket))) {
            throw new ForbiddenException("You are not allowed to change this ticket from " + from + " to " + to);
        }

        String comment = (request.comment() == null || request.comment().isBlank())
                ? null : request.comment().trim();
        if ((to == RESOLVED || to == PENDING_EMPLOYEE) && comment == null) {
            throw new BadRequestException("A comment is required when moving a ticket to " + to);
        }

        ticket.setStatus(to);
        if (comment != null) {
            saveComment(ticket, me, comment);
        }
        addHistory(ticket, me, from, to, describe(from, to, me, comment));

        return TicketResponse.from(ticket);
    }

    // ------------------------------------------------------------------ comments

    public CommentResponse addComment(Long ticketId, String text) {
        AuthUser auth = CurrentUser.get();
        User me = currentUser();
        Ticket ticket = loadViewable(ticketId);

        if (ticket.getStatus() == CLOSED) {
            throw new BadRequestException("A closed ticket cannot receive new comments");
        }

        TicketComment saved = saveComment(ticket, me, text.trim());

        TicketStatus status = ticket.getStatus();
        if (status == PENDING_EMPLOYEE && isOwner(auth, ticket)) {
            // The employee answered the agent's question: work continues.
            ticket.setStatus(IN_PROGRESS);
            addHistory(ticket, me, PENDING_EMPLOYEE, IN_PROGRESS,
                    "Comment added by " + me.getName() + "; employee responded, ticket is back IN_PROGRESS");
        } else {
            addHistory(ticket, me, status, status, "Comment added by " + me.getName());
        }
        return CommentResponse.from(saved);
    }

    // ------------------------------------------------------------------ helpers

    private PageResponse<TicketResponse> query(Specification<Ticket> spec, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt", "ticketId"));
        return PageResponse.from(ticketRepository.findAll(spec, pageable).map(TicketResponse::from));
    }

    private Ticket find(Long ticketId) {
        return ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket " + ticketId + " not found"));
    }

    /** Loads a ticket and checks that the current user is allowed to see it. */
    private Ticket loadViewable(Long ticketId) {
        AuthUser auth = CurrentUser.get();
        Ticket ticket = find(ticketId);
        if (!canView(auth, ticket)) {
            throw new ForbiddenException("You do not have access to this ticket");
        }
        return ticket;
    }

    private boolean canView(AuthUser auth, Ticket ticket) {
        return isAdminOrHr(auth) || isOwner(auth, ticket) || isAssignedAgent(auth, ticket);
    }

    private Set<Actor> actorsOf(AuthUser auth, Ticket ticket) {
        Set<Actor> actors = EnumSet.noneOf(Actor.class);
        if (isAdminOrHr(auth)) {
            actors.add(Actor.STAFF);
            actors.add(Actor.ADMIN_HR);
        }
        if (isAssignedAgent(auth, ticket)) {
            actors.add(Actor.STAFF);
        }
        if (isOwner(auth, ticket)) {
            actors.add(Actor.OWNER);
        }
        return actors;
    }

    private boolean isAdminOrHr(AuthUser auth) {
        return RoleNames.ADMIN.equals(auth.role()) || RoleNames.HR.equals(auth.role());
    }

    private boolean isOwner(AuthUser auth, Ticket ticket) {
        return ticket.getCreatedBy().getUserId().equals(auth.id());
    }

    private boolean isAssignedAgent(AuthUser auth, Ticket ticket) {
        return RoleNames.AGENT.equals(auth.role())
                && ticket.getAssignedTo() != null
                && ticket.getAssignedTo().getUserId().equals(auth.id());
    }

    private User currentUser() {
        return userRepository.findById(CurrentUser.get().id())
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
    }

    private TicketComment saveComment(Ticket ticket, User author, String text) {
        TicketComment comment = new TicketComment();
        comment.setTicket(ticket);
        comment.setAuthor(author);
        comment.setCommentText(text);
        return commentRepository.save(comment);
    }

    private void addHistory(Ticket ticket, User by, TicketStatus oldStatus, TicketStatus newStatus, String description) {
        TicketHistory history = new TicketHistory();
        history.setTicket(ticket);
        history.setActionBy(by);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setActionDescription(truncate(description));
        historyRepository.save(history);
    }

    private String describe(TicketStatus from, TicketStatus to, User by, String comment) {
        String text = switch (to) {
            case RESOLVED -> "Resolution provided by " + by.getName();
            case CLOSED -> "Ticket closed by " + by.getName();
            case PENDING_EMPLOYEE -> "Waiting for employee input, requested by " + by.getName();
            case IN_PROGRESS -> from == RESOLVED
                    ? "Resolution rejected, ticket reopened by " + by.getName()
                    : "Work in progress, updated by " + by.getName();
            default -> "Status changed from " + from + " to " + to + " by " + by.getName();
        };
        return comment == null ? text : text + ": " + comment;
    }

    private static String truncate(String text) {
        return text.length() <= HISTORY_TEXT_LIMIT ? text : text.substring(0, HISTORY_TEXT_LIMIT - 3) + "...";
    }
}
