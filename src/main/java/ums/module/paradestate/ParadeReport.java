package ums.module.paradestate;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** That a date's morning parade state has been reported, and by whom (its numbers are ParadeEntry rows). */
@Entity
@Table(name = "parade_report")
public class ParadeReport {

    @Id
    @Column(name = "state_date")
    private LocalDate stateDate;

    @Column(name = "updated_by_name")
    private String updatedByName;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public LocalDate getStateDate() { return stateDate; }
    public void setStateDate(LocalDate stateDate) { this.stateDate = stateDate; }
    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
