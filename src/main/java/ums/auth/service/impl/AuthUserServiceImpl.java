package ums.auth.service.impl;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.auth.service.AuthUserExt;
import ums.auth.service.AuthUserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;


@Service(value = "authUserService")

public class AuthUserServiceImpl implements AuthUserService {
    private static final int LOCK_MINUTES = 45;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Override
    public List<AuthUser> findByOrganizationId(Long id) {
        return authUserRepository.findByOrganizationId(id);
    }

    @Override
    public List<AuthUser> findByCreatedBy(Long id) {
        return authUserRepository.findByCreatedBy(id);
    }

    @Override
    public Page<AuthUser> findByCreatedBy(Long id, Pageable pageable) {
        return authUserRepository.findByCreatedBy(id, pageable);
    }

    //region Default Method
    @Override
    public List<AuthUser> findAll() {
        return authUserRepository.findAll();
    }

    @Override
    public AuthUser findById(Long id) {
        return authUserRepository.findById(id).orElse(null);
    }

    @Override
    public AuthUser save(AuthUser authUser) {
        return authUserRepository.save(authUser);
    }

    @Override
    public void delete(Long id) {
        authUserRepository.deleteById(id);
    }
    //endregion

    @Override
    public AuthUser findByUsername(String username) {
        return authUserRepository.findByUsername(username);
    }

    //For Not Availed
//    @Override
//    public AuthUser findByOwnOrganizationIdAndAppointmentId(Long OwnOrganizationId, Long AppointmentId) {
//        return authUserRepository.findByOwnOrganizationIdAndAppointmentId(OwnOrganizationId, AppointmentId);
//    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

        AuthUser authUser = authUserRepository.findByUsername(username);

        if (authUser == null)
            throw new UsernameNotFoundException("auth.badCredentials.label");

        if (!authUser.getEnabled())
            throw new RuntimeException("auth.account.disabled.label");

        // The failed-login lock ends by itself; a lock set by an administrator (no failed attempts counted) does not.
        if (authUser.getAccountLocked() && authUser.getFailedAttempt() > 3 && authUser.getLastFailedAt() != null
                && authUser.getLastFailedAt().isBefore(LocalDateTime.now().minusMinutes(LOCK_MINUTES))) {
            authUser.setAccountLocked(false);
            authUser.setFailedAttempt(0);
            authUser = authUserRepository.save(authUser);
        }

        if (authUser.getAccountLocked())
            throw new RuntimeException("auth.accountLocked.label");

        if (authUser.getCredentialsExpired())
            throw new RuntimeException("auth.credentialsExpired.label");

        if (authUser.getAccountExpired())
            throw new RuntimeException("auth.accountExpired.label");

        return new AuthUserExt(authUser);
    }

//    @Override
//    public List<Object> getUserList() {
//        return authUserRepository.getUserList();
//    }


    @Override
    public AuthUser findByOwnOrganizationIdAndAppointmentId(Long ownOrgId, Long appointmentId) {
        return authUserRepository.findByOwnOrganizationIdAndAppointmentId(ownOrgId, appointmentId);
    }

    @Override
    public List<AuthUser> findByOrganizationIdAndAuthorityIdIsNotNull(Long id) {
        return authUserRepository.findByOrganizationIdAndAuthorityIdIsNotNull(id);
    }


    @Override
    public List<AuthUser> findByEnabledTrue() {
        return authUserRepository.findByEnabledTrue();
    }

}
