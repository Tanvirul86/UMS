package ums.model.auth;

import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import jakarta.persistence.*;
import java.math.BigInteger;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "AUTH_USER")
public class AuthUser   {

    @Id
    @Column(name = "ID", updatable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotEmpty
    @Column(name = "USERNAME", length = 30, unique = true, nullable = false)
    private String username;

    @NotEmpty
    @Column(name = "PASSWORD", length = 128, nullable = false)
    private String password;

    @NotEmpty
    @Column(name = "EMAIL", length = 30, unique = true)
    private String email;

    @NotEmpty
    @Column(name = "MOBILE", length = 30, unique = true)
    private String mobile;

    @Column(name = "NID")
    private String nid;

    @NotEmpty
    @Column(name = "FULL_NAME", length = 64, nullable = false)
    private String fullName;

    @Column(name = "GENDER", length = 30, nullable = false)
    private String gender;

    @Column(name = "ENABLED", nullable = false)
    private Boolean enabled = Boolean.TRUE;

    @Column(name = "ACCOUNT_EXPIRED", nullable = false)
    private Boolean accountExpired = Boolean.FALSE;

    @Column(name = "ACCOUNT_LOCKED", nullable = false)
    private Boolean accountLocked = Boolean.FALSE;

    @Column(name = "CREDENTIALS_EXPIRED", nullable = false)
    private Boolean credentialsExpired = Boolean.FALSE;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "own_organization_id")
    private Long ownOrganizationId;

    @Column(name = "appointment_id")
    private Long appointmentId;

    @Column(name = "ba_no")
    private String baNo;

    @Column(name = "rank_id")
    private Long rankId;

    @Column(name = "leave_address")
    private String leaveAddress;

    @Column(name = "photos", length=100000)
    private String photos;

    @Column(name = "signature", length=100000)
    private String signature;

    @Column(name = "authority_Id")
    private Long authorityId;

    @Column(name = "own_organization_parent_id")
    private Long ownOrganizationParentId;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_date", nullable = false)
    private Timestamp createdDate;

    @Column(name = "failed_attempt_time")
    private Time failedAttemptTime;

    /** Date and time of the last wrong password; failedAttemptTime has no date, so it cannot time the lock. */
    @Column(name = "last_failed_at")
    private java.time.LocalDateTime lastFailedAt;

    @Column(name = "failed_attempt")
    private int failedAttempt=0;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "AUTH_USER_AUTH_ROLE",
            joinColumns = {
                    @JoinColumn(name = "AUTH_USER_ID")},
            inverseJoinColumns = {
                    @JoinColumn(name = "AUTH_ROLE_ID")})
    private Set<AuthRole> authRoles = new LinkedHashSet<>();

    public AuthUser() {
    }

    @Transient
    private String rePassword;

    @Transient
    private String oldPassword;

    @Transient
    private String postName;
    /*----------------------------------------------*/
    public Set<GrantedAuthority> getGrantedAuthorities() {
        Set<GrantedAuthority> grantedAuthorities = new LinkedHashSet<>();
        for (AuthRole role : authRoles) {
            grantedAuthorities.add(new SimpleGrantedAuthority("ROLE_" + role.getAuthority()));
        }
        return grantedAuthorities;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
//        this.password = new BCryptPasswordEncoder().encode(password);;
        this.password = password;
    }

    public Set<AuthRole> getAuthRoles() {
        return authRoles;
    }

    public void setAuthRoles(Set<AuthRole> authRoles) {
        this.authRoles = authRoles;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Boolean getAccountExpired() {
        return accountExpired;
    }

    public void setAccountExpired(Boolean accountExpired) {
        this.accountExpired = accountExpired;
    }

    public Boolean getAccountLocked() {
        return accountLocked;
    }

    public void setAccountLocked(Boolean accountLocked) {
        this.accountLocked = accountLocked;
    }

    public Boolean getCredentialsExpired() {
        return credentialsExpired;
    }

    public void setCredentialsExpired(Boolean credentialsExpired) {
        this.credentialsExpired = credentialsExpired;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    @Override
    public String toString() {
        return username;
    }

    public String getRePassword() {
        return rePassword;
    }

    public void setRePassword(String rePassword) {
        this.rePassword = rePassword;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getNid() {
        return nid;
    }

    public void setNid(String nid) {
        this.nid = nid;
    }

    public String getPostName() {
        return postName;
    }

    public void setPostName(String postName) {
        this.postName = postName;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(Long organizationId) {
        this.organizationId = organizationId;
    }

    public Long getOwnOrganizationId() {
        return ownOrganizationId;
    }

    public void setOwnOrganizationId(Long ownOrganizationId) {
        this.ownOrganizationId = ownOrganizationId;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Timestamp getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Timestamp createdDate) {
        this.createdDate = createdDate;
    }

    public String getBaNo() {
        return baNo;
    }

    public void setBaNo(String baNo) {
        this.baNo = baNo;
    }

    public Long getRankId() {
        return rankId;
    }

    public void setRankId(Long rankId) {
        this.rankId = rankId;
    }

    public String getLeaveAddress() {
        return leaveAddress;
    }

    public void setLeaveAddress(String leaveAddress) {
        this.leaveAddress = leaveAddress;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public Long getAuthorityId() {
        return authorityId;
    }

    public void setAuthorityId(Long authorityId) {
        this.authorityId = authorityId;
    }

    public String getPhotos() {
        return photos;
    }

    public void setPhotos(String photos) {
        this.photos = photos;
    }

    public Long getOwnOrganizationParentId() {
        return ownOrganizationParentId;
    }

    public void setOwnOrganizationParentId(Long ownOrganizationParentId) {
        this.ownOrganizationParentId = ownOrganizationParentId;
    }

    public String getOldPassword() {
        return oldPassword;
    }

    public void setOldPassword(String oldPassword) {
        this.oldPassword = oldPassword;
    }

    public Time getFailedAttemptTime() {
        return failedAttemptTime;
    }

    public void setFailedAttemptTime(Time failedAttemptTime) {
        this.failedAttemptTime = failedAttemptTime;
    }

    public java.time.LocalDateTime getLastFailedAt() {
        return lastFailedAt;
    }

    public void setLastFailedAt(java.time.LocalDateTime lastFailedAt) {
        this.lastFailedAt = lastFailedAt;
    }

    public int getFailedAttempt() {
        return failedAttempt;
    }

    public void setFailedAttempt(int failedAttempt) {
        this.failedAttempt = failedAttempt;
    }
}
