package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.ImpEvent;

import java.time.LocalDate;
import java.util.List;

public interface ImpEventRepository extends JpaRepository<ImpEvent, Long> {

    List<ImpEvent> findTop10ByEventDateGreaterThanEqualOrderByEventDateAscIdAsc(LocalDate from);

    List<ImpEvent> findByEventDateGreaterThanEqualOrderByEventDateAscIdAsc(LocalDate from);

    List<ImpEvent> findTop50ByEventDateLessThanOrderByEventDateDescIdDesc(LocalDate before);
}
