package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.model.DailyOrderDuty;

import java.time.LocalDate;
import java.util.List;

public interface DailyOrderDutyRepository extends JpaRepository<DailyOrderDuty, Long> {

    /** The duty detailed for a date in the daily orders, newest order first (a later order overrides an earlier one). */
    @Query("select d from DailyOrderDuty d where d.dutyDate = :date order by d.order.orderDate desc, d.seq asc")
    List<DailyOrderDuty> findForDate(@Param("date") LocalDate date);
}
