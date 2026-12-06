package ums.model;

import jakarta.persistence.*;
import ums.service.DailyOrderService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The CO's Daily Orders Part-1 (দৈনিক আদেশাবলী ১ম খন্ড) for one date: header, duty roster, numbered paragraphs
 * and the signature. rawText keeps a plain-text copy (used by the dashboard); orders saved before the
 * structured form have only rawText.
 */
@Entity
@Table(name = "daily_order")
public class DailyOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_date", nullable = false, unique = true)
    private LocalDate orderDate;

    @Lob
    @Column(name = "raw_text", nullable = false, columnDefinition = "TEXT")
    private String rawText;

    /** প্রকাশনার সংখ্যা */
    @Column(name = "issue_no", length = 20)
    private String issueNo;

    /** স্থান */
    @Column(name = "place", length = 200)
    private String place;

    /** The CO line under আদেশক্রমে. */
    @Column(name = "header_line", length = 500)
    private String headerLine;

    /** Serial (ক্রমিক) of the duty roster paragraph (পাহারা এবং কর্তব্য). */
    @Column(name = "duty_serial", length = 20)
    private String dutySerial;

    @Column(name = "sign_name", length = 200)
    private String signName;

    @Column(name = "sign_rank", length = 100)
    private String signRank;

    @Column(name = "sign_appt", length = 100)
    private String signAppt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<DailyOrderPara> paras = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("category ASC, seq ASC")
    private List<DailyOrderDuty> duties = new ArrayList<>();

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_by_name")
    private String updatedByName;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }

    public String getRawText() { return rawText; }
    public void setRawText(String rawText) { this.rawText = rawText; }

    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }

    public String getPlace() { return place; }
    public void setPlace(String place) { this.place = place; }

    public String getHeaderLine() { return headerLine; }
    public void setHeaderLine(String headerLine) { this.headerLine = headerLine; }

    public String getDutySerial() { return dutySerial; }
    public void setDutySerial(String dutySerial) { this.dutySerial = dutySerial; }

    public String getSignName() { return signName; }
    public void setSignName(String signName) { this.signName = signName; }

    public String getSignRank() { return signRank; }
    public void setSignRank(String signRank) { this.signRank = signRank; }

    public String getSignAppt() { return signAppt; }
    public void setSignAppt(String signAppt) { this.signAppt = signAppt; }

    public List<DailyOrderPara> getParas() { return paras; }
    public void setParas(List<DailyOrderPara> paras) { this.paras = paras; }

    public List<DailyOrderDuty> getDuties() { return duties; }
    public void setDuties(List<DailyOrderDuty> duties) { this.duties = duties; }

    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }

    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    /** True when the order was saved with the structured form (header / duty / paragraphs). */
    public boolean isStructured() {
        return issueNo != null || headerLine != null || !paras.isEmpty() || !duties.isEmpty();
    }

    /** The duty rows of one category, in order. */
    public List<DailyOrderDuty> dutyRows(String category) {
        List<DailyOrderDuty> rows = new ArrayList<>();
        for (DailyOrderDuty d : duties) if (category.equals(d.getCategory())) rows.add(d);
        rows.sort((a, b) -> Integer.compare(a.getSeq(), b.getSeq()));
        return rows;
    }

    public boolean isHasDuty() {
        return duties.stream().anyMatch(DailyOrderDuty::isFilled);
    }

    public String getIssueLabel() { return DailyOrderService.bn(issueNo); }
    public String getDutySerialLabel() { return DailyOrderService.bn(dutySerial); }
    public String getDateLabel() { return DailyOrderService.bnDate(orderDate); }
}
