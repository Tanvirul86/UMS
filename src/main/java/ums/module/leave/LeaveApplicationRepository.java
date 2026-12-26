package ums.module.leave;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.module.leave.LeaveApplication.Status;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveApplicationRepository extends JpaRepository<LeaveApplication, Long> {

    List<LeaveApplication> findTop100ByUserIdOrderByFromDateDescIdDesc(Long userId);

    List<LeaveApplication> findByStatusOrderByCreatedAtAsc(Status status);

    /** The member's open leave that overlaps [from, to]. */
    List<LeaveApplication> findByUserIdAndStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqual(
            Long userId, Collection<Status> statuses, LocalDate to, LocalDate from);

    List<LeaveApplication> findTop300ByOrderByFromDateDescIdDesc();

    List<LeaveApplication> findTop300ByStatusOrderByFromDateDescIdDesc(Status status);

    /** Approved leave covering the date (who is on leave that day). */
    List<LeaveApplication> findByStatusAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(
            Status status, LocalDate date, LocalDate sameDate);

    long countByStatus(Status status);

    /**
     * The application, locked for the rest of the transaction (SELECT ... FOR UPDATE), so that two clicks or two
     * approvers cannot change the same leave at once (one pending request, one joining, consistent dates).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LeaveApplication l where l.id = :id")
    Optional<LeaveApplication> lockById(@Param("id") Long id);

    /** Every application of a member (member-wise history), latest first. */
    List<LeaveApplication> findByUserIdOrderByFromDateDescIdDesc(Long userId);

    /** Applications of the statuses whose period overlaps [from, to] (reports, calendar, balance). */
    List<LeaveApplication> findByStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAscIdAsc(
            Collection<Status> statuses, LocalDate to, LocalDate from);

    /** Applications of a member, of the statuses, overlapping [from, to] (balance). */
    List<LeaveApplication> findByUserIdAndStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(
            Long userId, Collection<Status> statuses, LocalDate to, LocalDate from);

    /** Applications that start in [from, to] (any status: reports by application). */
    List<LeaveApplication> findByFromDateBetweenOrderByFromDateAscIdAsc(LocalDate from, LocalDate to);

    /** Approved leave starting in [from, to] (upcoming leave). */
    List<LeaveApplication> findByStatusAndFromDateBetweenOrderByFromDateAscIdAsc(Status status, LocalDate from, LocalDate to);

    long countByStatusAndFromDateBetween(Status status, LocalDate from, LocalDate to);

    /** Approved, tracked, not joined, last day = the given day (due back the day after). */
    List<LeaveApplication> findByStatusAndReturnTrackedTrueAndJoinedOnIsNullAndToDateOrderByIdAsc(Status status, LocalDate toDate);

    /** Approved, tracked, not joined, last day before the given day (overdue when that day is yesterday). */
    List<LeaveApplication> findByStatusAndReturnTrackedTrueAndJoinedOnIsNullAndToDateLessThanOrderByToDateAscIdAsc(Status status, LocalDate before);

    /** Sets return tracking where it was never set: tracked when the leave ends on or after the cut day. */
    @Modifying
    @Query("update LeaveApplication l set l.returnTracked = case when l.toDate >= :cut then true else false end "
            + "where l.returnTracked is null")
    int initReturnTracked(@Param("cut") LocalDate cut);
}
