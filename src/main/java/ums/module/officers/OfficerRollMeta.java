package ums.module.officers;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Settings of the officers' nominal roll (one row, id 1): the attached section's title and the Auth per rank. */
@Entity
@Table(name = "officer_roll_meta")
public class OfficerRollMeta {

    @Id
    private Long id = 1L;

    /** Title of the ATTACHED section, e.g. অস্থায়ী সংযুক্তি (১৫ নভেম্বর ২০২৬ হতে ১৬ জানুয়ারি ২০২৭). */
    @Column(name = "attached_title", length = 300)
    private String attachedTitle;

    @Column(name = "auth_ltcol")
    private Integer authLtCol;

    @Column(name = "auth_maj")
    private Integer authMaj;

    @Column(name = "auth_capt")
    private Integer authCapt;

    @Column(name = "auth_lt")
    private Integer authLt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by_name", length = 150)
    private String updatedByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAttachedTitle() { return attachedTitle; }
    public void setAttachedTitle(String attachedTitle) { this.attachedTitle = attachedTitle; }
    public Integer getAuthLtCol() { return authLtCol; }
    public void setAuthLtCol(Integer authLtCol) { this.authLtCol = authLtCol; }
    public Integer getAuthMaj() { return authMaj; }
    public void setAuthMaj(Integer authMaj) { this.authMaj = authMaj; }
    public Integer getAuthCapt() { return authCapt; }
    public void setAuthCapt(Integer authCapt) { this.authCapt = authCapt; }
    public Integer getAuthLt() { return authLt; }
    public void setAuthLt(Integer authLt) { this.authLt = authLt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }
}
