package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.DailyOrder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyOrderRepository extends JpaRepository<DailyOrder, Long> {

    Optional<DailyOrder> findByOrderDate(LocalDate orderDate);

    List<DailyOrder> findTop30ByOrderByOrderDateDesc();

    /** The last order before a date (a new day's form starts from it). */
    Optional<DailyOrder> findFirstByOrderDateLessThanOrderByOrderDateDesc(LocalDate date);
}
