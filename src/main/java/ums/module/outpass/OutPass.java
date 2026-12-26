package ums.module.outpass;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * One out-pass request: a member asks to be out of lines on a date between two times.
 *
 * Flow: PENDING -> APPROVED / REJECTED by an approver (Access: outpass EDIT), or TIMEOUT when nobody decided
 * before the return time. An approved request is closed by the member's "I have returned" (arrivalAt); until then
 * it is overdue once the return time has passed.
 *
 * A request that overlaps or touches one the member already has that day (pending or approved) is an EXTENSION of
 * it: approving the extension widens the original to cover both time ranges and approves it.
 */
@Entity
@Table(name = "out_pass", indexes = {
        @Index(name = "ix_out_pass_user_date", columnList = "user_id, out_date"),
        @Index(name = "ix_out_pass_status", columnList = "status")})
public class OutPass {

    public enum Status { PENDING, APPROVED, REJECTED, TIMEOUT }

    public enum Type { NEW, EXTENSION }

    /** Declared in sort order: HIGH first. */
    public enum Priority { HIGH, MEDIUM, LOW }

    /** Return later than this is after curfew (shown as a warning, not refused). */
    public static final LocalTime CURFEW = LocalTime.of(22, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Name, rank and BA no of the member when the request was made. */
    @Column(name = "requester_name")
    private String requesterName;

    @Column(name = "requester_rank")
    private String requesterRank;

    @Column(name = "requester_ba_no")
    private String requesterBaNo;

    @Column(name = "out_date", nullable = false)
    private LocalDate outDate;

    @Column(name = "out_time", nullable = false)
    private LocalTime outTime;

    @Column(name = "expected_return", nullable = false)
    private LocalTime expectedReturn;

    @Column(name = "cause", nullable = false, length = 500)
    private String cause;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", length = 10, nullable = false)
    private Priority priority = Priority.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 10, nullable = false)
    private Status status = Status.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 10, nullable = false)
    private Type type = Type.NEW;

    /** For an EXTENSION: the request it extends. */
    @Column(name = "original_id")
    private Long originalId;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_by_name")
    private String decidedByName;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "arrival_at")
    private LocalDateTime arrivalAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** For an EXTENSION, filled in by the service for display: the original's times before the merge. */
    @Transient
    private OutPass original;

    // ------------------------------------------------------------------ derived

    public boolean isAfterCurfew() {
        return expectedReturn != null && expectedReturn.isAfter(CURFEW);
    }

    public boolean isExtension() {
        return type == Type.EXTENSION;
    }

    /** Approved, not back yet, and the return time has passed. */
    public boolean isOverdue(LocalDateTime now) {
        return status == Status.APPROVED && type == Type.NEW && arrivalAt == null
                && LocalDateTime.of(outDate, expectedReturn).isBefore(now);
    }

    /** Minutes past the return time (0 when not overdue). */
    public long minutesOverdue(LocalDateTime now) {
        return isOverdue(now) ? java.time.Duration.between(LocalDateTime.of(outDate, expectedReturn), now).toMinutes() : 0;
    }

    /** How long the member is out, e.g. "3 h 30 min" or "45 min". */
    public String getDurationLabel() {
        if (outTime == null || expectedReturn == null) return "";
        long minutes = java.time.Duration.between(outTime, expectedReturn).toMinutes();
        if (minutes <= 0) return "";
        long h = minutes / 60, m = minutes % 60;
        return h == 0 ? m + " min" : (m == 0 ? h + " h" : h + " h " + m + " min");
    }

    public String getDisplayName() {
        return requesterRank == null || requesterRank.isBlank() ? requesterName : requesterRank + " " + requesterName;
    }

    // ------------------------------------------------------------------ accessors

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getRequesterRank() { return requesterRank; }
    public void setRequesterRank(String requesterRank) { this.requesterRank = requesterRank; }

    public String getRequesterBaNo() { return requesterBaNo; }
    public void setRequesterBaNo(String requesterBaNo) { this.requesterBaNo = requesterBaNo; }

    public LocalDate getOutDate() { return outDate; }
    public void setOutDate(LocalDate outDate) { this.outDate = outDate; }

    public LocalTime getOutTime() { return outTime; }
    public void setOutTime(LocalTime outTime) { this.outTime = outTime; }

    public LocalTime getExpectedReturn() { return expectedReturn; }
    public void setExpectedReturn(LocalTime expectedReturn) { this.expectedReturn = expectedReturn; }

    public String getCause() { return cause; }
    public void setCause(String cause) { this.cause = cause; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public Long getOriginalId() { return originalId; }
    public void setOriginalId(Long originalId) { this.originalId = originalId; }

    public Long getDecidedBy() { return decidedBy; }
    public void setDecidedBy(Long decidedBy) { this.decidedBy = decidedBy; }

    public String getDecidedByName() { return decidedByName; }
    public void setDecidedByName(String decidedByName) { this.decidedByName = decidedByName; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDateTime getArrivalAt() { return arrivalAt; }
    public void setArrivalAt(LocalDateTime arrivalAt) { this.arrivalAt = arrivalAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public OutPass getOriginal() { return original; }
    public void setOriginal(OutPass original) { this.original = original; }
}
