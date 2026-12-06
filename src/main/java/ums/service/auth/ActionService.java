package ums.service.auth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ums.model.auth.Action;
import java.util.List;

public interface ActionService {

    List<Action> findByBnNameContaining(String bnName);

    List<Action> findByIsActiveTrue();

    //region Default Method
    Page<Action> findAll(Pageable pageable);

    Action findById(Long id);

    Action save(Action action);

    void delete(Long id);
    //endregion
}
