package ums.auth.repo;

import ums.auth.model.AuthRole;

import org.springframework.data.jpa.repository.JpaRepository;


public interface AuthRoleRepository extends JpaRepository<AuthRole, Long> {
}
