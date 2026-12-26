package ums.auth.service;

import ums.auth.model.LoginHistory;
import ums.auth.repo.LoginHistoryRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service(value = "LoginHistoryService")
public class LoginHistoryServiceImpl implements LoginHistoryService {

    @Autowired
    private LoginHistoryRepository loginHistoryRepository;

    //region Default Method
    @Override
    public List<LoginHistory> findAll() {
        return loginHistoryRepository.findAll();
    }

    @Override
    public LoginHistory findById(Long id) {
        return loginHistoryRepository.findById(id).orElse(null);
    }

    @Override
    public LoginHistory save(LoginHistory loginHistory) {
        return loginHistoryRepository.save(loginHistory);
    }

    @Override
    public void delete(Long id) {
        loginHistoryRepository.deleteById(id);
    }
    //endregion

}
