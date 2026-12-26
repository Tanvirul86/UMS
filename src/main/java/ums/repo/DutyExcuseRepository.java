package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ums.model.DutyExcuse;

import java.time.LocalDate;
import java.util.List;

public interface DutyExcuseRepository extends JpaRepository<DutyExcuse, Long> {

    List<DutyExcuse> findByExcuseDate(LocalDate date);

    boolean existsByExcuseDateAndUserId(LocalDate date, Long userId);

    @Modifying
    @Query("delete from DutyExcuse e where e.excuseDate = ?1 and e.userId = ?2")
    void deleteFor(LocalDate date, Long userId);

    @Modifying
    @Query("delete from DutyExcuse e where e.excuseDate = ?1")
    void deleteByDate(LocalDate date);
}
