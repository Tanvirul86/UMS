package ums.module.paradestate;

import jakarta.persistence.*;

import java.time.LocalDate;

/** A row added to one date's morning parade state beside the form's own rows (e.g. ফুটবল). Its numbers are ParadeEntry rows. */
@Entity
@Table(name = "parade_custom_row", uniqueConstraints = @UniqueConstraint(name = "uk_parade_custom_row", columnNames = {"state_date", "row_key"}))
public class ParadeCustomRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_date", nullable = false)
    private LocalDate stateDate;

    /** "xp1" / "xd1" / "xa1": the letter is the section, see ParadeLayout.customSection. */
    @Column(name = "row_key", nullable = false, length = 30)
    private String rowKey;

    @Column(name = "label", nullable = false, length = 100)
    private String label;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getStateDate() { return stateDate; }
    public void setStateDate(LocalDate stateDate) { this.stateDate = stateDate; }
    public String getRowKey() { return rowKey; }
    public void setRowKey(String rowKey) { this.rowKey = rowKey; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
}
