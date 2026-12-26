package ums.module.outpass;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.module.outpass.OutPass.Status;
import ums.module.outpass.OutPass.Type;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

public interface OutPassRepository extends JpaRepository<OutPass, Long> {

    List<OutPass> findTop100ByUserIdOrderByOutDateDescOutTimeDescIdDesc(Long userId);

    List<OutPass> findByStatusOrderByCreatedAtAsc(Status status);

    List<OutPass> findByUserIdAndOutDateAndTypeAndStatusIn(Long userId, LocalDate outDate, Type type, Collection<Status> statuses);

    List<OutPass> findByStatusAndTypeAndArrivalAtIsNullAndOutDateLessThanEqual(Status status, Type type, LocalDate outDate);

    List<OutPass> findTop300ByOrderByOutDateDescOutTimeDescIdDesc();

    List<OutPass> findTop300ByStatusOrderByOutDateDescOutTimeDescIdDesc(Status status);

    List<OutPass> findTop300ByOutDateOrderByOutTimeDescIdDesc(LocalDate outDate);

    List<OutPass> findTop300ByOutDateAndStatusOrderByOutTimeDescIdDesc(LocalDate outDate, Status status);

    long countByStatus(Status status);

    /** Pending requests whose return time has passed become TIMEOUT. Returns how many changed. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update OutPass p set p.status = ums.module.outpass.OutPass.Status.TIMEOUT"
            + " where p.status = ums.module.outpass.OutPass.Status.PENDING"
            + " and (p.outDate < :today or (p.outDate = :today and p.expectedReturn <= :now))")
    int expirePending(@Param("today") LocalDate today, @Param("now") LocalTime now);
}
