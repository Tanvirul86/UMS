package ums.module.paradestate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ParadeReportRepository extends JpaRepository<ParadeReport, LocalDate> {

    List<ParadeReport> findTop30ByOrderByStateDateDesc();

    Optional<ParadeReport> findFirstByStateDateLessThanOrderByStateDateDesc(LocalDate date);
}
