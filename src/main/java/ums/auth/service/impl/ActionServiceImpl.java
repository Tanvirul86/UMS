package ums.auth.service.impl;

import ums.auth.model.Action;
import ums.auth.repo.ActionRepository;
import ums.auth.service.ActionService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service(value = "ActionService")
public class ActionServiceImpl implements ActionService {

    @Autowired
    private ActionRepository actionRepository;

    @Override
    public List<Action> findByBnNameContaining(String bnName) {
        return actionRepository.findByBnNameContaining(bnName);
    }

    @Override
    public List<Action> findByIsActiveTrue() {
        return actionRepository.findByIsActiveTrue();
    }

    //region Default Method
    @Override
    public Page<Action> findAll(Pageable pageable) {
        return actionRepository.findAll(pageable);
    }

    @Override
    public Action findById(Long id) {
        return actionRepository.findById(id).orElse(null);
    }

    @Override
    public Action save(Action action) {
        return actionRepository.save(action);
    }

    @Override
    public void delete(Long id) {
        actionRepository.deleteById(id);
    }
    //endregion

}
