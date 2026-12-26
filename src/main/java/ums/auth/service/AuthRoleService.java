package ums.auth.service;

import ums.auth.model.AuthRole;

import jakarta.servlet.http.HttpSession;
import java.util.List;


public interface AuthRoleService {

    List<AuthRole> findAll();

    AuthRole findById(Long id);

    AuthRole save(AuthRole authUser);

    void delete(Long pid);

}
