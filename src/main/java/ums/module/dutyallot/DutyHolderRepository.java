package ums.module.dutyallot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DutyHolderRepository extends JpaRepository<DutyHolder, Long> {

    List<DutyHolder> findByDutyKeyOrderBySinceAscIdAsc(String dutyKey);
}
