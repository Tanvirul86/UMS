package ums.module.sigeqpt;

import jakarta.persistence.*;

import java.math.BigDecimal;

/**
 * One line of the state of signal equipment. stateId null = the live state; otherwise a saved copy (SigEqptState).
 * Items of a section with the same groupCode share one Auth (taken from the group's first item), like the paper
 * form's merged cells; Held is per item and the group's Dfc / Sur come from the group's total.
 */
@Entity
@Table(name = "sig_eqpt_item", indexes = @Index(name = "ix_sig_eqpt_item_state", columnList = "state_id, section, seq"))
public class SigEqptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_id")
    private Long stateId;

    /** radio, exch or line (SigEqptService.SECTIONS). */
    @Column(name = "section", nullable = false, length = 10)
    private String section;

    @Column(name = "seq", nullable = false)
    private int seq;

    @Column(name = "nomenclature", nullable = false, length = 200)
    private String nomenclature;

    /** A/U: Nos, KM, ... */
    @Column(name = "unit", length = 20)
    private String unit;

    @Column(name = "group_code", length = 10)
    private String groupCode;

    @Column(name = "auth", precision = 12, scale = 3)
    private BigDecimal auth;

    @Column(name = "held", precision = 12, scale = 3)
    private BigDecimal held;

    /** Held written with a star (e.g. *05: some on loan, see Rmk). */
    @Column(name = "held_mark", nullable = false)
    private boolean heldMark;

    @Column(name = "rmk", length = 300)
    private String rmk;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getStateId() { return stateId; }
    public void setStateId(Long stateId) { this.stateId = stateId; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public String getNomenclature() { return nomenclature; }
    public void setNomenclature(String nomenclature) { this.nomenclature = nomenclature; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getGroupCode() { return groupCode; }
    public void setGroupCode(String groupCode) { this.groupCode = groupCode; }
    public BigDecimal getAuth() { return auth; }
    public void setAuth(BigDecimal auth) { this.auth = auth; }
    public BigDecimal getHeld() { return held; }
    public void setHeld(BigDecimal held) { this.held = held; }
    public boolean isHeldMark() { return heldMark; }
    public void setHeldMark(boolean heldMark) { this.heldMark = heldMark; }
    public String getRmk() { return rmk; }
    public void setRmk(String rmk) { this.rmk = rmk; }
}
