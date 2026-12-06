package ums.service.auth;

import ums.model.AuthRequestMap;
import java.util.List;

public interface AuthRequestMapService {
    List<AuthRequestMap> findAll();

    AuthRequestMap findById(Long id);

    AuthRequestMap save(AuthRequestMap authRequestMap);

    void delete(Long pid);
}
