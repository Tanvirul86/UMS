package ums.service;

import ums.model.Unit;
import ums.repo.UnitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.List;

@Service(value = "UnitService")
public class UnitServiceImpl implements UnitService {

    @Autowired
    private UnitRepository unitRepository;

    @Override
    public Page<Unit> findPage(Pageable pageable) {
        return unitRepository.findAll(pageable);
    }

    //region Default Method
    @Override
    public List<Unit> findAll() {
        return unitRepository.findAll();
    }

    @Override
    public Unit findById(Long id) {
        return unitRepository.findById(id).orElse(null);
    }

    @Override
    public Unit save(Unit unit) {
        return unitRepository.save(unit);
    }

    @Override
    public void delete(Long id) {
        unitRepository.deleteById(id);
    }
    //endregion

}
