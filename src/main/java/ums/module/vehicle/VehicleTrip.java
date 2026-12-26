package ums.module.vehicle;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One movement of a vehicle: out with a driver and purpose, back in with the closing km. */
@Entity
@Table(name = "vehicle_trip", indexes = @Index(name = "ix_vehicle_trip_out", columnList = "out_at"))
public class VehicleTrip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    /** The vehicle's reg no at the time (kept for the log). */
    @Column(name = "reg_no", nullable = false, length = 40)
    private String regNo;

    @Column(name = "driver", nullable = false, length = 100)
    private String driver;

    @Column(name = "purpose", nullable = false, length = 200)
    private String purpose;

    @Column(name = "destination", length = 150)
    private String destination;

    @Column(name = "out_at", nullable = false)
    private LocalDateTime outAt;

    @Column(name = "in_at")
    private LocalDateTime inAt;

    @Column(name = "km_out")
    private Integer kmOut;

    @Column(name = "km_in")
    private Integer kmIn;

    @Column(name = "authorized_by", length = 120)
    private String authorizedBy;

    public boolean isOpen() { return inAt == null; }

    /** Distance driven, when both readings are known. */
    public Integer getKmRun() { return kmOut == null || kmIn == null ? null : kmIn - kmOut; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getRegNo() { return regNo; }
    public void setRegNo(String regNo) { this.regNo = regNo; }
    public String getDriver() { return driver; }
    public void setDriver(String driver) { this.driver = driver; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public LocalDateTime getOutAt() { return outAt; }
    public void setOutAt(LocalDateTime outAt) { this.outAt = outAt; }
    public LocalDateTime getInAt() { return inAt; }
    public void setInAt(LocalDateTime inAt) { this.inAt = inAt; }
    public Integer getKmOut() { return kmOut; }
    public void setKmOut(Integer kmOut) { this.kmOut = kmOut; }
    public Integer getKmIn() { return kmIn; }
    public void setKmIn(Integer kmIn) { this.kmIn = kmIn; }
    public String getAuthorizedBy() { return authorizedBy; }
    public void setAuthorizedBy(String authorizedBy) { this.authorizedBy = authorizedBy; }
}
