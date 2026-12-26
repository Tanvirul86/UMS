package ums.module.unitstrength;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Strength by category of the battalion ("bn") or one company / section ("radio", "op", "hq", "eme"), shown on the
 * dashboard's Unit Strength card and edited on the Unit Strength page. A company without a row is "not set".
 */
@Entity
@Table(name = "unit_strength")
public class UnitStrength {

    @Id
    @Column(name = "unit_key", length = 20)
    private String unitKey;

    @Column(name = "officers", nullable = false)
    private long officers;

    @Column(name = "jcos", nullable = false)
    private long jcos;

    @Column(name = "ors", nullable = false)
    private long ors;

    @Column(name = "nce", nullable = false)
    private long nce;

    @Column(name = "ncu", nullable = false)
    private long ncu;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_by_name")
    private String updatedByName;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Counts in the order of the dashboard legend: Officers, JCOs, ORs, NCE, NCU. */
    public long[] counts() {
        return new long[]{officers, jcos, ors, nce, ncu};
    }

    public String getUnitKey() { return unitKey; }
    public void setUnitKey(String unitKey) { this.unitKey = unitKey; }

    public long getOfficers() { return officers; }
    public void setOfficers(long officers) { this.officers = officers; }

    public long getJcos() { return jcos; }
    public void setJcos(long jcos) { this.jcos = jcos; }

    public long getOrs() { return ors; }
    public void setOrs(long ors) { this.ors = ors; }

    public long getNce() { return nce; }
    public void setNce(long nce) { this.nce = nce; }

    public long getNcu() { return ncu; }
    public void setNcu(long ncu) { this.ncu = ncu; }

    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }

    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
