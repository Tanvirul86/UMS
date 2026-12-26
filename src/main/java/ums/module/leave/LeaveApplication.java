package ums.module.leave;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * A member's leave application. Flow: PENDING -> APPROVED / REJECTED by an approver (Access: leave EDIT, e.g. Adjt,
 * BSM, Coy Comd), or CANCELLED by the member while still pending.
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

    /** Calendar days, both ends included. */
    public long getDays() {
        return fromDate == null || toDate == null ? 0 : ChronoUnit.DAYS.between(fromDate, toDate) + 1;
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
}
