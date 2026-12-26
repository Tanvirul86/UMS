package ums.module.dutyallot;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface DutyAssignmentRepository extends JpaRepository<DutyAssignment, Long> {

    List<DutyAssignment> findByDutyDate(LocalDate date);

    boolean existsByDutyKey(String dutyKey);

    /** Every assignment from..to (both included). */
    List<DutyAssignment> findByDutyDateBetween(LocalDate from, LocalDate to);

    List<DutyAssignment> findByUserIdAndDutyDateBetweenOrderByDutyDateDesc(Long userId, LocalDate from, LocalDate to);

    @Query("select distinct a.dutyDate from DutyAssignment a order by a.dutyDate desc")
    List<LocalDate> recentDates(Pageable page);

    @Modifying
    @Query("delete from DutyAssignment a where a.dutyDate = ?1")
    void deleteByDate(LocalDate date);
}
