package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.DutyHolder;

import java.util.List;

public interface DutyHolderRepository extends JpaRepository<DutyHolder, Long> {

    List<DutyHolder> findByDutyKeyOrderBySinceAscIdAsc(String dutyKey);
}
