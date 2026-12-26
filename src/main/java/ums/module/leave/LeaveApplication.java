package ums.module.leave;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * A member's leave application. Flow: PENDING -> APPROVED / REJECTED by an approver (Access: leave EDIT, e.g. Adjt,
 * CSM, Coy Comd), or CANCELLED by the member while still pending. An approved leave can then be extended or
 * cancelled on the member's request (LeaveEvent, decided by the same approvers) and is closed by the joining
 * confirmation. APPROVED + fromDate..toDate is always the period the member is away (Parade State, Duty Allotment).
 */
@Entity
@Table(name = "leave_application", indexes = {
        @Index(name = "ix_leave_user", columnList = "user_id, from_date"),
        @Index(name = "ix_leave_status", columnList = "status")})
public class LeaveApplication {

    public enum Status { PENDING, APPROVED, REJECTED, CANCELLED }

    /** Leave types as the unit writes them (P/LVE, C/LVE, R/LVE in the manpower register). */
    public enum Type {
        P_LVE("P/Lve"), C_LVE("C/Lve"), R_LVE("R/Lve"), SICK("Sick Lve"), OTHER("Other");

        private final String label;

        Type(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Name, rank and army / BA no of the member when applying. */
    @Column(name = "requester_name")
    private String requesterName;

    @Column(name = "requester_rank")
    private String requesterRank;

    @Column(name = "requester_no")
    private String requesterNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", length = 10, nullable = false)
    private Type leaveType;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date", nullable = false)
    private LocalDate toDate;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "leave_address", length = 300)
    private String leaveAddress;

    @Column(name = "contact_no", length = 30)
    private String contactNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 10, nullable = false)
    private Status status = Status.PENDING;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_by_name")
    private String decidedByName;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * The last day as first approved, kept once an approved extension or an early joining moves toDate (toDate is
     * always the period the member is actually away, which Parade State and Duty Allotment read). Null = unchanged.
     */
    @Column(name = "original_to_date")
    private LocalDate originalToDate;

    /** Actual joining date, confirmed by the Adjt / Admin (menu "leave-joining" EDIT). Null = not joined yet. */
    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @Column(name = "joined_by")
    private Long joinedBy;

    @Column(name = "joined_by_name")
    private String joinedByName;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;

    @Column(name = "joining_remarks", length = 300)
    private String joiningRemarks;

    /**
     * Whether the member's return is tracked (overdue if not joined by the expected date). Set for every leave
     * applied for since joining tracking came in; leave that ended before it is not tracked (LeaveReturnTracking).
     */
    @Column(name = "return_tracked")
    private Boolean returnTracked;

    /** Calendar days, both ends included. */
    public long getDays() {
        return fromDate == null || toDate == null ? 0 : ChronoUnit.DAYS.between(fromDate, toDate) + 1;
    }

    /** The day the member is due back: the day after the last day of leave. */
    public LocalDate getExpectedReturn() {
        return toDate == null ? null : toDate.plusDays(1);
    }

    public boolean isJoined() {
        return joinedOn != null;
    }

    /** Days the member joined after the expected return (0 when on time, early or not joined yet). */
    public long getDaysLate() {
        if (joinedOn == null || toDate == null) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(getExpectedReturn(), joinedOn));
    }

    /** Days past the expected return without joining, today; 0 when not overdue. */
    public long getOverdueDays() {
        if (status != Status.APPROVED || !Boolean.TRUE.equals(returnTracked) || joinedOn != null || toDate == null) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(getExpectedReturn(), LocalDate.now()));
    }

    public boolean isExtended() {
        return originalToDate != null && toDate != null && toDate.isAfter(originalToDate);
    }

    public boolean isCurtailed() {
        return originalToDate != null && toDate != null && toDate.isBefore(originalToDate);
    }

    public String getDisplayName() {
        return requesterRank == null || requesterRank.isBlank() ? requesterName : requesterRank + " " + requesterName;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getRequesterRank() { return requesterRank; }
    public void setRequesterRank(String requesterRank) { this.requesterRank = requesterRank; }

    public String getRequesterNo() { return requesterNo; }
    public void setRequesterNo(String requesterNo) { this.requesterNo = requesterNo; }

    public Type getLeaveType() { return leaveType; }
    public void setLeaveType(Type leaveType) { this.leaveType = leaveType; }

    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }

    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getLeaveAddress() { return leaveAddress; }
    public void setLeaveAddress(String leaveAddress) { this.leaveAddress = leaveAddress; }

    public String getContactNo() { return contactNo; }
    public void setContactNo(String contactNo) { this.contactNo = contactNo; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public Long getDecidedBy() { return decidedBy; }
    public void setDecidedBy(Long decidedBy) { this.decidedBy = decidedBy; }

    public String getDecidedByName() { return decidedByName; }
    public void setDecidedByName(String decidedByName) { this.decidedByName = decidedByName; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDate getOriginalToDate() { return originalToDate; }
    public void setOriginalToDate(LocalDate originalToDate) { this.originalToDate = originalToDate; }

    public LocalDate getJoinedOn() { return joinedOn; }
    public void setJoinedOn(LocalDate joinedOn) { this.joinedOn = joinedOn; }

    public Long getJoinedBy() { return joinedBy; }
    public void setJoinedBy(Long joinedBy) { this.joinedBy = joinedBy; }

    public String getJoinedByName() { return joinedByName; }
    public void setJoinedByName(String joinedByName) { this.joinedByName = joinedByName; }

    public LocalDateTime getJoinedAt() { return joinedAt; }
    public void setJoinedAt(LocalDateTime joinedAt) { this.joinedAt = joinedAt; }

    public String getJoiningRemarks() { return joiningRemarks; }
    public void setJoiningRemarks(String joiningRemarks) { this.joiningRemarks = joiningRemarks; }

    public Boolean getReturnTracked() { return returnTracked; }
    public void setReturnTracked(Boolean returnTracked) { this.returnTracked = returnTracked; }
}
