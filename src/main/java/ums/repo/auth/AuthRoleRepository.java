package ums.repo.auth;

import ums.model.auth.AuthRole;
import ums.model.auth.AuthUser;
import org.springframework.data.jpa.repository.JpaRepository;


public interface AuthRoleRepository extends JpaRepository<AuthRole, Long> {
}
