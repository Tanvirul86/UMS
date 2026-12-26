package ums.auth.service.impl;

import ums.auth.model.AuthRole;
import ums.auth.repo.AuthRoleRepository;
import ums.auth.service.AuthRoleService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;


@Service(value = "authRoleService")

public class AuthRoleServiceImpl implements AuthRoleService {
    @Autowired
    private AuthRoleRepository authRoleRepository;

    @Override
    public List<AuthRole> findAll() {
        return authRoleRepository.findAll();
    }

    @Override
    public AuthRole findById(Long id) {
        return authRoleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("AuthRole not found: " + id));
    }

    @Override
    public AuthRole save(AuthRole authUser) {
        return authRoleRepository.save(authUser);
    }

    @Override
    public void delete(Long id) {
        authRoleRepository.deleteById(id);
    }

}
