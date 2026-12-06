package ums.service;

import ums.model.Unit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface UnitService {

    Page<Unit> findPage(Pageable pageable);

    //region Default Method
    List<Unit> findAll();

    Unit findById(Long id);

    Unit save(Unit unit);

    void delete(Long id);
    //endregion
}
