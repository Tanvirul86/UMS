package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.LeaveApplication;
import ums.model.LeaveApplication.Status;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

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
}
