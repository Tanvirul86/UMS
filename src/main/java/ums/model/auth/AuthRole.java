package ums.model.auth;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "AUTH_ROLE")
public class AuthRole  {

    @Id
    @Column(name = "ID", updatable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(name = "AUTHORITY", length = 30, unique = true)
    private String authority;

    @Column(name = "BN_AUTHORITY", length = 60, unique = true)
    private String bnAuthority;

    @Column(name = "IS_ACTIVE", nullable = false)
    private boolean isActive = true;

    @ManyToMany(mappedBy = "authRoles")
    private Set<AuthUser> authUsers = new HashSet();

    public AuthRole() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public AuthRole(String authority) {
        this.authority = authority;
    }

    public String getAuthority() {
        return authority;
    }

    public void setAuthority(String authority) {
        this.authority = authority == null ? null : authority.trim();
    }

    public String getBnAuthority() {
        return bnAuthority;
    }

    public void setBnAuthority(String bnAuthority) {
        this.bnAuthority = bnAuthority == null ? null : bnAuthority.trim();
    }

    public boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
    }

    public Set<AuthUser> getAuthUsers() {
        return authUsers;
    }

    public void setAuthUsers(Set<AuthUser> authUsers) {
        this.authUsers = authUsers;
    }

    @Override
    public String toString() {
        return authority;
    }

}
