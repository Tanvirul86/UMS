package ums.module.leave;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * The yearly entitlement of one leave type, set by an administrator (menu "leave-balance" EDIT). A type without a row,
 * or without days, has no entitlement: nothing is counted against it and nothing is blocked. With days, the approved
 * days of that type in a calendar year are its used leave; with enforce on, an application or extension that would
 * go past the entitlement is refused.
 */
@Entity
@Table(name = "leave_entitlement", uniqueConstraints = @UniqueConstraint(name = "uk_leave_entitlement_type", columnNames = "leave_type"))
public class LeaveEntitlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", length = 10, nullable = false)
    private LeaveApplication.Type leaveType;

    /** Days a member may take of this type in a calendar year; null = not limited. */
    @Column(name = "days_per_year")
    private Integer daysPerYear;

    /** Refuse applications and extensions beyond the entitlement (otherwise it is only shown). */
    @Column(name = "enforce", nullable = false)
    private boolean enforce;

    @Column(name = "updated_by_name")
    private String updatedByName;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LeaveApplication.Type getLeaveType() { return leaveType; }
    public void setLeaveType(LeaveApplication.Type leaveType) { this.leaveType = leaveType; }

    public Integer getDaysPerYear() { return daysPerYear; }
    public void setDaysPerYear(Integer daysPerYear) { this.daysPerYear = daysPerYear; }

    public boolean isEnforce() { return enforce; }
    public void setEnforce(boolean enforce) { this.enforce = enforce; }

    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
