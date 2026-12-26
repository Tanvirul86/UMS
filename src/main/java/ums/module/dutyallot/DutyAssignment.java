package ums.module.dutyallot;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One member on one duty for one date (a member has at most one duty a day). The duty is a duty row of the parade
 * state, so the day's allotment gives the parade state's duty numbers. Rank and points are kept as allotted, so
 * the 30-day count does not change when the requirements change later.
 */
@Entity
@Table(name = "duty_assignment",
        uniqueConstraints = @UniqueConstraint(name = "uk_duty_assignment", columnNames = {"duty_date", "user_id"}),
        indexes = {@Index(name = "ix_duty_assignment_date", columnList = "duty_date"),
                @Index(name = "ix_duty_assignment_user", columnList = "user_id, duty_date")})
public class DutyAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "duty_date", nullable = false)
    private LocalDate dutyDate;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "duty_key", nullable = false, length = 30)
    private String dutyKey;

    /** The member's Manpower State rank column when allotted ("Snk", "JCO", ...). */
    @Column(name = "rank_key", nullable = false, length = 10)
    private String rankKey;

    @Column(name = "points", nullable = false)
    private int points = 1;

    /** Chosen by the automatic allotment (true) or by a user (false). */
    @Column(name = "auto", nullable = false)
    private boolean auto;

    @Column(name = "created_by_name")
    private String createdByName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getDutyDate() { return dutyDate; }
    public void setDutyDate(LocalDate dutyDate) { this.dutyDate = dutyDate; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getDutyKey() { return dutyKey; }
    public void setDutyKey(String dutyKey) { this.dutyKey = dutyKey; }

    public String getRankKey() { return rankKey; }
    public void setRankKey(String rankKey) { this.rankKey = rankKey; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public boolean isAuto() { return auto; }
    public void setAuto(boolean auto) { this.auto = auto; }

    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
