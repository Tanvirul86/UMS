package ums.auth.service;

import ums.auth.model.AuthUser;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetailsService;

import jakarta.servlet.http.HttpSession;
import javax.swing.plaf.synth.Region;
import java.util.List;


public interface AuthUserService extends UserDetailsService {

    List<AuthUser> findByOrganizationId(Long id);

    List<AuthUser> findByCreatedBy(Long id);
    Page<AuthUser> findByCreatedBy(Long id, Pageable pageable);

    //region Default Method
    List<AuthUser> findAll();

    AuthUser findById(Long id);

    AuthUser save(AuthUser authUser);

    void delete(Long pid);
    //endregion

    AuthUser findByUsername(String username);

    // For Not Availed
//    AuthUser findByOwnOrganizationIdAAndAppointmentId(Long OwnOrganizationId, Long AppointmentId);

//    List<Object> getUserList();

//    List<AuthUser> findByOuterOrganizationAuthority(Long orgId, Long ownOrgId, Long appointmentId);
    AuthUser findByOwnOrganizationIdAndAppointmentId(Long ownOrgId, Long appointmentId);

    List<AuthUser> findByOrganizationIdAndAuthorityIdIsNotNull(Long id);


    List<AuthUser> findByEnabledTrue();

}
