package ums.auth.model;

import jakarta.persistence.*;
import java.sql.Timestamp;


@Entity
@Table(name = "login_history")
public class LoginHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true)
    private Long id;

    @Column(name = "IP")
    private String IP;

    @Column(name = "MAC")
    private String MAC;

    @Column(name = "logged_in_time", nullable = true)
    private Timestamp loggedInTime;

    @Column(name = "logged_out_time", nullable = true)
    private Timestamp loggedOutTime;

    @Column(name = "action_date", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Timestamp actionDate;

    @Column(name = "action_by")
    private Long actionBy;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "is_logged")
    private boolean isLogged;

////////////////////////////////////////////////////////////////////////////

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getIP() {
        return IP;
    }

    public void setIP(String IP) {
        this.IP = IP;
    }

    public String getMAC() {
        return MAC;
    }

    public void setMAC(String MAC) {
        this.MAC = MAC;
    }

    public Timestamp getLoggedInTime() {
        return loggedInTime;
    }

    public void setLoggedInTime(Timestamp loggedInTime) {
        this.loggedInTime = loggedInTime;
    }

    public Timestamp getLoggedOutTime() {
        return loggedOutTime;
    }

    public void setLoggedOutTime(Timestamp loggedOutTime) {
        this.loggedOutTime = loggedOutTime;
    }

    public Timestamp getActionDate() {
        return actionDate;
    }

    public void setActionDate(Timestamp actionDate) {
        this.actionDate = actionDate;
    }

    public Long getActionBy() {
        return actionBy;
    }

    public void setActionBy(Long actionBy) {
        this.actionBy = actionBy;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(Long organizationId) {
        this.organizationId = organizationId;
    }

    public boolean isLogged() {
        return isLogged;
    }

    public void setLogged(boolean logged) {
        isLogged = logged;
    }
}