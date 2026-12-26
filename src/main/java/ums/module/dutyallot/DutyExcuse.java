package ums.module.dutyallot;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A member taken off a duty by hand for one date (× or ↻ Next): the automatic allotment does not put them on any
 * duty that date again, e.g. a member who is sick without leave. Putting them on a duty by hand removes it.
 */
@Entity
@Table(name = "duty_excuse", uniqueConstraints = @UniqueConstraint(name = "uk_duty_excuse", columnNames = {"excuse_date", "user_id"}))
public class DutyExcuse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "excuse_date", nullable = false)
    private LocalDate excuseDate;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "created_by_name")
    private String createdByName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getExcuseDate() { return excuseDate; }
    public void setExcuseDate(LocalDate excuseDate) { this.excuseDate = excuseDate; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
