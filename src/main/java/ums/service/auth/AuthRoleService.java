package ums.service.auth;

import ums.model.auth.AuthRole;
import jakarta.servlet.http.HttpSession;
import java.util.List;


public interface AuthRoleService {

    List<AuthRole> findAll();

    AuthRole findById(Long id);

    AuthRole save(AuthRole authUser);

    void delete(Long pid);

}
