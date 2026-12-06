package ums.serviceImpl.auth;

import ums.model.auth.AuthUser;
import ums.repo.auth.AuthUserRepository;
import ums.service.auth.AuthUserExt;
import ums.service.auth.AuthUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;


@Service(value = "authUserService")

public class AuthUserServiceImpl implements AuthUserService {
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
