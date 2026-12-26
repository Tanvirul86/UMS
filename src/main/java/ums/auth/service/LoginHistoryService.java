package ums.auth.service;

import ums.auth.model.LoginHistory;

import java.util.List;

public interface LoginHistoryService {

    //region Default Method
    List<LoginHistory> findAll();

    LoginHistory findById(Long id);

    LoginHistory save(LoginHistory loginHistory);

    void delete(Long id);
    //endregion
}
