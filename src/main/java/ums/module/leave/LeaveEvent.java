package ums.module.leave;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * One line of a leave application's history (the audit trail), and the member's requests on an approved leave.
 * <ul>
 *   <li>APPLIED, APPROVED, REJECTED, CANCELLED: what happened to the application (state DONE).</li>
 *   <li>EXTENSION, CANCELLATION: the member's request, PENDING until an approver (leave EDIT) approves or rejects it,
 *       or the member withdraws it. An extension carries the last day before (oldToDate) and asked for (newToDate).</li>
 *   <li>JOINING: the member's return confirmed (leave-joining EDIT), with the joining date; oldToDate / newToDate when
 *       the joining was early and the leave was cut short.</li>
 * </ul>
 * Rows are never deleted; the application itself is never deleted either.
 */
@Entity
@Table(name = "leave_event", indexes = {
        @Index(name = "ix_leave_event_leave", columnList = "leave_id, created_at"),
        @Index(name = "ix_leave_event_state", columnList = "state")})
public class LeaveEvent {

    public enum Kind {
        APPLIED("Applied"), APPROVED("Approved"), REJECTED("Rejected"), CANCELLED("Cancelled"),
        EXTENSION("Extension request"), CANCELLATION("Cancellation request"), JOINING("Joining confirmed");

        private final String label;

        Kind(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    public enum State { DONE, PENDING, APPROVED, REJECTED, WITHDRAWN }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "leave_id", nullable = false)
    private Long leaveId;

    /** The member whose leave it is. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 15, nullable = false)
    private Kind kind;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", length = 10, nullable = false)
    private State state = State.DONE;

    @Column(name = "old_to_date")
    private LocalDate oldToDate;

    @Column(name = "new_to_date")
    private LocalDate newToDate;

    @Column(name = "joined_on")
    private LocalDate joinedOn;

    /** The member's reason (requests) or the note of the action. */
    @Column(name = "reason", length = 500)
    private String reason;

    /** Who did it / asked for it (name with rank). */
    @Column(name = "by_id")
    private Long byId;

    @Column(name = "by_name")
    private String byName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_by_name")
    private String decidedByName;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "remarks", length = 500)
    private String remarks;

    public boolean isRequest() {
        return kind == Kind.EXTENSION || kind == Kind.CANCELLATION;
    }

    public boolean isPending() {
        return state == State.PENDING;
    }

    /** Extra days an extension asks for. */
    public long getExtraDays() {
        return oldToDate == null || newToDate == null ? 0 : ChronoUnit.DAYS.between(oldToDate, newToDate);
    }

    /** The return (joining) date the extension asks for: the day after the new last day. */
    public LocalDate getNewReturn() {
        return newToDate == null ? null : newToDate.plusDays(1);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getLeaveId() { return leaveId; }
    public void setLeaveId(Long leaveId) { this.leaveId = leaveId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }

    public State getState() { return state; }
    public void setState(State state) { this.state = state; }

    public LocalDate getOldToDate() { return oldToDate; }
    public void setOldToDate(LocalDate oldToDate) { this.oldToDate = oldToDate; }

    public LocalDate getNewToDate() { return newToDate; }
    public void setNewToDate(LocalDate newToDate) { this.newToDate = newToDate; }

    public LocalDate getJoinedOn() { return joinedOn; }
    public void setJoinedOn(LocalDate joinedOn) { this.joinedOn = joinedOn; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Long getById() { return byId; }
    public void setById(Long byId) { this.byId = byId; }

    public String getByName() { return byName; }
    public void setByName(String byName) { this.byName = byName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Long getDecidedBy() { return decidedBy; }
    public void setDecidedBy(Long decidedBy) { this.decidedBy = decidedBy; }

    public String getDecidedByName() { return decidedByName; }
    public void setDecidedByName(String decidedByName) { this.decidedByName = decidedByName; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
