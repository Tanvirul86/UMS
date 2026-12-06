package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.ParadeReport;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ParadeReportRepository extends JpaRepository<ParadeReport, LocalDate> {

    List<ParadeReport> findTop30ByOrderByStateDateDesc();

    Optional<ParadeReport> findFirstByStateDateLessThanOrderByStateDateDesc(LocalDate date);
}
