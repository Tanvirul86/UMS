package ums.master;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;


@Entity
@Table(name = "`rank`")
public class Rank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true)
    private Long id;

    @Column(name = "en_name", unique = true, nullable = false)
    private String enName;

    @Column(name = "bn_name")
    private String bnName;

    @Column(name = "short_name")
    private String shortName;

    @Column(name = "priority")
    private String priority;

    @Column(name = "is_active")
    private boolean isActive = true;

////////////////////////////////////////////////////////////////////////////


    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    // Serialized as "name" for backward compatibility: the /com/wings and /com/hierarchy
    // JSON endpoints reuse this class as a generic id/name pair, and their frontend JS
    // (master/orgMapAppt/form.html, delete.html) reads item.name.
    @JsonProperty("name")
    public String getEnName() {
        return enName;
    }

    public void setEnName(String enName) {
        this.enName = enName;
    }

    public String getBnName() {
        return bnName;
    }

    public void setBnName(String bnName) {
        this.bnName = bnName;
    }

    public String getShortName() {
        return shortName;
    }

    public void setShortName(String shortName) {
        this.shortName = shortName;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
    }
}