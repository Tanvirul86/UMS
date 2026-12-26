package ums.module.dutyallot;

import jakarta.persistence.*;

/**
 * How many members of one rank a duty needs every day, e.g. কোয়ার্টার গার্ড x Snk = 6. The duty is a duty row of the
 * parade state (ParadeLayout, "d_qgd"), the rank a Manpower State column (ManpowerService.COLUMNS, "Snk").
 * The automatic allotment (DutyAllotService) fills these every day.
 */
@Entity
@Table(name = "duty_requirement", uniqueConstraints = @UniqueConstraint(name = "uk_duty_requirement", columnNames = {"duty_key", "rank_key"}))
public class DutyRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "duty_key", nullable = false, length = 30)
    private String dutyKey;

    @Column(name = "rank_key", nullable = false, length = 10)
    private String rankKey;

    @Column(name = "needed", nullable = false)
    private int needed;

    /** Only members of this coy (ManpowerService.COYS key); null = any coy. Same for every rank of the duty. */
    @Column(name = "coy", length = 10)
    private String coy;

    /** Only members of these trades, comma separated ("DVR, OPR"); null = any trade. Same for every rank of the duty. */
    @Column(name = "trade", length = 100)
    private String trade;

    /** Weight of one day of this duty in the 30-day count (a 24-hour guard can count more than a short task). */
    @Column(name = "points", nullable = false)
    private int points = 1;

    /**
     * Fixed duty: the same members keep it day after day (DutyHolder) until released by hand, instead of a fair pick
     * every day. Same for every rank of the duty.
     */
    @Column(name = "is_fixed", nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT 0")
    private boolean fixed;

    public boolean isFixed() { return fixed; }
    public void setFixed(boolean fixed) { this.fixed = fixed; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDutyKey() { return dutyKey; }
    public void setDutyKey(String dutyKey) { this.dutyKey = dutyKey; }

    public String getRankKey() { return rankKey; }
    public void setRankKey(String rankKey) { this.rankKey = rankKey; }

    public int getNeeded() { return needed; }
    public void setNeeded(int needed) { this.needed = needed; }

    public String getCoy() { return coy; }
    public void setCoy(String coy) { this.coy = coy; }

    public String getTrade() { return trade; }
    public void setTrade(String trade) { this.trade = trade; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
}
