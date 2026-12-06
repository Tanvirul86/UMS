package ums.model;

import jakarta.persistence.*;
import ums.service.DailyOrderService;

import java.time.LocalDate;

/** One row of the duty roster (পাহারা এবং কর্তব্য) of a daily order: category, date, rank and name. */
@Entity
@Table(name = "daily_order_duty")
public class DailyOrderDuty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private DailyOrder order;

    /** One of DailyOrderService.DUTY_CATEGORIES keys (officer, jco, nco, clk, runner). */
    @Column(name = "category", length = 20, nullable = false)
    private String category;

    @Column(name = "seq", nullable = false)
    private int seq;

    @Column(name = "duty_date")
    private LocalDate dutyDate;

    @Column(name = "rank_label", length = 100)
    private String rankLabel;

    @Column(name = "name", length = 200)
    private String name;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public DailyOrder getOrder() { return order; }
    public void setOrder(DailyOrder order) { this.order = order; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }

    public LocalDate getDutyDate() { return dutyDate; }
    public void setDutyDate(LocalDate dutyDate) { this.dutyDate = dutyDate; }

    public String getRankLabel() { return rankLabel; }
    public void setRankLabel(String rankLabel) { this.rankLabel = rankLabel; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public boolean isFilled() {
        return (rankLabel != null && !rankLabel.isBlank()) || (name != null && !name.isBlank());
    }

    public String getDateLabel() { return DailyOrderService.bnDate(dutyDate); }
}
