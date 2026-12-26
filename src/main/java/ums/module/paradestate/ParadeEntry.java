package ums.module.paradestate;

import jakarta.persistence.*;

import java.time.LocalDate;

/** One number of the daily morning parade state: date x row (e.g. "parade") x column (e.g. "hq_or"). Zero is not stored. */
@Entity
@Table(name = "parade_entry", uniqueConstraints = @UniqueConstraint(name = "uk_parade_entry", columnNames = {"state_date", "row_key", "col_key"}),
        indexes = @Index(name = "ix_parade_entry_date", columnList = "state_date"))
public class ParadeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_date", nullable = false)
    private LocalDate stateDate;

    @Column(name = "row_key", nullable = false, length = 30)
    private String rowKey;

    @Column(name = "col_key", nullable = false, length = 20)
    private String colKey;

    @Column(name = "value", nullable = false)
    private int value;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getStateDate() { return stateDate; }
    public void setStateDate(LocalDate stateDate) { this.stateDate = stateDate; }
    public String getRowKey() { return rowKey; }
    public void setRowKey(String rowKey) { this.rowKey = rowKey; }
    public String getColKey() { return colKey; }
    public void setColKey(String colKey) { this.colKey = colKey; }
    public int getValue() { return value; }
    public void setValue(int value) { this.value = value; }
}
