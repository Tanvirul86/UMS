package ums.module.unitduty;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** The unit's duty personnel for one date (Duty Officer / JCO / NCO / Clk / Runner); shown on the dashboard. */
@Entity
@Table(name = "unit_duty")
public class UnitDuty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "duty_date", nullable = false, unique = true)
    private LocalDate dutyDate;

    @Column(name = "officer", length = 100)
    private String officer;

    @Column(name = "jco", length = 100)
    private String jco;

    @Column(name = "nco", length = 100)
    private String nco;

    @Column(name = "clk", length = 100)
    private String clk;

    @Column(name = "runner", length = 100)
    private String runner;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_by_name")
    private String updatedByName;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getDutyDate() { return dutyDate; }
    public void setDutyDate(LocalDate dutyDate) { this.dutyDate = dutyDate; }

    public String getOfficer() { return officer; }
    public void setOfficer(String officer) { this.officer = officer; }

    public String getJco() { return jco; }
    public void setJco(String jco) { this.jco = jco; }

    public String getNco() { return nco; }
    public void setNco(String nco) { this.nco = nco; }

    public String getClk() { return clk; }
    public void setClk(String clk) { this.clk = clk; }

    public String getRunner() { return runner; }
    public void setRunner(String runner) { this.runner = runner; }

    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }

    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
