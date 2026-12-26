package ums.module.dutyallot;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The member who keeps a fixed duty (DutyRequirement.fixed) day after day, e.g. an office runner for a month. The
 * automatic allotment picks the holders once and then puts them on the duty every day they can do it; while one is on
 * leave, exempt or kept off for the day, a replacement covers that day only. A holder stays until released by hand.
 * A member holds at most one fixed duty.
 */
@Entity
@Table(name = "duty_holder", uniqueConstraints = @UniqueConstraint(name = "uk_duty_holder_user", columnNames = "user_id"),
        indexes = @Index(name = "ix_duty_holder_duty", columnList = "duty_key"))
public class DutyHolder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "duty_key", nullable = false, length = 30)
    private String dutyKey;

    /** The member's Manpower State rank column when made holder ("Snk", "JCO", ...). */
    @Column(name = "rank_key", nullable = false, length = 10)
    private String rankKey;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** First day on the duty as holder. */
    @Column(name = "since", nullable = false)
    private LocalDate since;

    /** Picked by the automatic allotment (true) or by a user (false). */
    @Column(name = "auto", nullable = false)
    private boolean auto;

    @Column(name = "created_by_name")
    private String createdByName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDutyKey() { return dutyKey; }
    public void setDutyKey(String dutyKey) { this.dutyKey = dutyKey; }

    public String getRankKey() { return rankKey; }
    public void setRankKey(String rankKey) { this.rankKey = rankKey; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public LocalDate getSince() { return since; }
    public void setSince(LocalDate since) { this.since = since; }

    public boolean isAuto() { return auto; }
    public void setAuto(boolean auto) { this.auto = auto; }

    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
