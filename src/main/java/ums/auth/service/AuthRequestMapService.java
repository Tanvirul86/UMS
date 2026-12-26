package ums.auth.service;

import ums.auth.model.AuthRequestMap;

import java.util.List;

public interface AuthRequestMapService {
    List<AuthRequestMap> findAll();

    AuthRequestMap findById(Long id);

    AuthRequestMap save(AuthRequestMap authRequestMap);

    void delete(Long pid);
}
