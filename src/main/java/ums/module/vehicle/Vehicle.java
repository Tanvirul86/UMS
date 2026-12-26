package ums.module.vehicle;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A unit vehicle in the MT register. Its status follows the trips (On Duty while a trip is open). */
@Entity
@Table(name = "vehicle")
public class Vehicle {

    public enum Status {
        AVAILABLE("Available"), ON_DUTY("On Duty"), UNDER_REPAIR("Under Repair"), OFF_ROAD("Off Road");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Registration / BA number of the vehicle. */
    @Column(name = "reg_no", nullable = false, unique = true, length = 40)
    private String regNo;

    /** e.g. Jeep, Pickup, Truck 3 Ton, Bus, Motorcycle. */
    @Column(name = "veh_type", nullable = false, length = 60)
    private String vehType;

    @Column(name = "make_model", length = 100)
    private String makeModel;

    /** Driver normally assigned to it (rank and name); optional. */
    @Column(name = "driver", length = 100)
    private String driver;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 15)
    private Status status = Status.AVAILABLE;

    @Column(name = "remarks", length = 300)
    private String remarks;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRegNo() { return regNo; }
    public void setRegNo(String regNo) { this.regNo = regNo; }
    public String getVehType() { return vehType; }
    public void setVehType(String vehType) { this.vehType = vehType; }
    public String getMakeModel() { return makeModel; }
    public void setMakeModel(String makeModel) { this.makeModel = makeModel; }
    public String getDriver() { return driver; }
    public void setDriver(String driver) { this.driver = driver; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
