package ums.module.sigeqpt;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A saved copy of the state of signal equipment, made at every save (history). */
@Entity
@Table(name = "sig_eqpt_state")
public class SigEqptState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saved_at", nullable = false)
    private LocalDateTime savedAt;

    @Column(name = "saved_by_name", length = 150)
    private String savedByName;

    @Column(name = "item_count")
    private Integer itemCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDateTime getSavedAt() { return savedAt; }
    public void setSavedAt(LocalDateTime savedAt) { this.savedAt = savedAt; }
    public String getSavedByName() { return savedByName; }
    public void setSavedByName(String savedByName) { this.savedByName = savedByName; }
    public Integer getItemCount() { return itemCount; }
    public void setItemCount(Integer itemCount) { this.itemCount = itemCount; }
}
