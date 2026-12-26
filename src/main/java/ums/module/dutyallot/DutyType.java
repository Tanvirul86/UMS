package ums.module.dutyallot;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A duty added on the Duty Allot page beside the parade state's own duty rows (ParadeLayout). Its key is "d_u" + id:
 * the allotment, the requirement and the parade state row all use that key, like the form's own "d_qgd".
 */
@Entity
@Table(name = "duty_type")
public class DutyType {

    public static final String KEY_PREFIX = "d_u";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "label", nullable = false, length = 100)
    private String label;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public String getKey() { return KEY_PREFIX + id; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
