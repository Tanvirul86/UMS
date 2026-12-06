package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitDuty;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UnitDutyRepository extends JpaRepository<UnitDuty, Long> {

    Optional<UnitDuty> findByDutyDate(LocalDate dutyDate);

    List<UnitDuty> findTop30ByOrderByDutyDateDesc();
}
